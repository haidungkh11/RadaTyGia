package vn.radartygia.gapcurve.service.impl;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import vn.radartygia.gapcurve.dto.CreateGapCurveRequest;
import vn.radartygia.gapcurve.dto.GapCurveDetail;
import vn.radartygia.gapcurve.dto.GapCurveDraft;
import vn.radartygia.gapcurve.dto.GapRowInput;
import vn.radartygia.gapcurve.dto.GapRowResponse;
import vn.radartygia.gapcurve.entity.Basis;
import vn.radartygia.gapcurve.entity.Tenor;
import vn.radartygia.gapcurve.service.GapCurveFileService;
import vn.radartygia.gapcurve.service.GapCurveService;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.shared.web.ApiException.FieldError;

/**
 * File format (Excel sheets / CSV sections):
 * <pre>
 * ty_gia:          ngay | spot_mua | spot_ban          (one data row)
 * duong_cong_gap:  ky_han | so_ngay | gap_mua | gap_ban | diem_mua | diem_ban   (10 rows)
 * </pre>
 * Per side, a filled gap wins; leave the gap empty to enter points. Decimal separator "." or "," (no thousands
 * separators). CSV: the two sections one after the other, separated by ";" (or ","), UTF-8.
 */
@Service
public class GapCurveFileServiceImpl implements GapCurveFileService {

    static final String SHEET_SPOT = "ty_gia";
    static final String SHEET_CURVE = "duong_cong_gap";
    private static final String[] SPOT_HEADER = {"ngay", "spot_mua", "spot_ban"};
    private static final String[] CURVE_HEADER = {"ky_han", "so_ngay", "gap_mua", "gap_ban", "diem_mua", "diem_ban"};
    private static final Pattern GAP = Pattern.compile(GapRowInput.GAP);
    private static final Pattern POINT = Pattern.compile(GapRowInput.POINT);
    private static final Pattern SPOT = Pattern.compile(CreateGapCurveRequest.SPOT);
    private static final DateTimeFormatter VN_DATE = DateTimeFormatter.ofPattern("d/M/uuuu");

    private final GapCurveService gapCurveService;

    public GapCurveFileServiceImpl(GapCurveService gapCurveService) {
        this.gapCurveService = gapCurveService;
    }

    // ================================================================= import

    /** A sheet as rows of trimmed cell texts plus a function naming a cell for error messages. */
    private record Grid(List<List<String>> rows, BiFunction<Integer, Integer, String> ref) {

        String get(int r, int c) {
            if (r >= rows.size() || c >= rows.get(r).size()) {
                return null;
            }
            String v = rows.get(r).get(c);
            return v == null || v.isBlank() ? null : v.strip();
        }

        boolean blankRow(int r) {
            return rows.get(r).stream().allMatch(v -> v == null || v.isBlank());
        }
    }

    @Override
    public GapCurveDraft parse(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw bad("IMPORT_EMPTY", "File rỗng.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw bad("IMPORT_TOO_LARGE", "File vượt quá 1 MB.");
        }
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase(Locale.ROOT);
        Map<String, Grid> grids;
        try (InputStream in = file.getInputStream()) {
            if (name.endsWith(".xlsx")) {
                grids = readXlsx(in);
            } else if (name.endsWith(".csv")) {
                grids = readCsv(in);
            } else {
                throw bad("IMPORT_UNSUPPORTED", "Chỉ hỗ trợ file .xlsx hoặc .csv.");
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ApiException api) {
                throw api;
            }
            throw bad("IMPORT_UNREADABLE", "Không đọc được file. Hãy dùng file mẫu (.xlsx) hoặc CSV UTF-8.");
        }
        return toDraft(grids.get(SHEET_SPOT), grids.get(SHEET_CURVE));
    }

    private static Map<String, Grid> readXlsx(InputStream in) throws IOException {
        try (Workbook wb = new XSSFWorkbook(in)) {
            Sheet spot = wb.getSheet(SHEET_SPOT);
            Sheet curve = wb.getSheet(SHEET_CURVE);
            List<FieldError> errors = new ArrayList<>();
            if (spot == null) {
                errors.add(new FieldError(SHEET_SPOT, "Thiếu sheet \"" + SHEET_SPOT + "\"."));
            }
            if (curve == null) {
                errors.add(new FieldError(SHEET_CURVE, "Thiếu sheet \"" + SHEET_CURVE + "\"."));
            }
            if (!errors.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "IMPORT_INVALID", "File không đúng mẫu.", errors);
            }
            return Map.of(SHEET_SPOT, sheetGrid(spot), SHEET_CURVE, sheetGrid(curve));
        }
    }

    private static Grid sheetGrid(Sheet sheet) {
        List<List<String>> rows = new ArrayList<>();
        int last = Math.min(sheet.getLastRowNum(), 200);
        for (int r = 0; r <= last; r++) {
            Row row = sheet.getRow(r);
            List<String> cells = new ArrayList<>();
            for (int c = 0; c < 6; c++) {
                cells.add(row == null ? null : cellText(row.getCell(c)));
            }
            rows.add(cells);
        }
        String name = sheet.getSheetName();
        return new Grid(rows, (r, c) -> name + "!" + new CellReference(r, c).formatAsString());
    }

    /** Text of a cell: dates as ISO, numbers as exact plain decimals (shortest double representation). */
    private static String cellText(Cell cell) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? cell.getLocalDateTimeCellValue().toLocalDate().toString()
                    : BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case STRING -> cell.getStringCellValue();
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> null;
        };
    }

    private static Map<String, Grid> readCsv(InputStream in) throws IOException {
        String text = new String(in.readNBytes((int) MAX_FILE_BYTES + 1), StandardCharsets.UTF_8).replace("\uFEFF", "");
        List<String> lines = text.lines().toList();
        String sep = lines.stream().filter(l -> !l.isBlank()).findFirst().filter(l -> l.contains(";")).isPresent() ? ";" : ",";
        int spotHeader = -1;
        int curveHeader = -1;
        for (int i = 0; i < lines.size(); i++) {
            String first = lines.get(i).split(Pattern.quote(sep), -1)[0].strip().toLowerCase(Locale.ROOT);
            if (first.equals(SPOT_HEADER[0]) && spotHeader < 0) {
                spotHeader = i;
            } else if (first.equals(CURVE_HEADER[0]) && curveHeader < 0) {
                curveHeader = i;
            }
        }
        if (spotHeader < 0 || curveHeader < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMPORT_INVALID", "CSV không đúng mẫu.", List.of(
                    new FieldError("csv", "Cần dòng tiêu đề \"ngay;spot_mua;spot_ban\" và \"ky_han;so_ngay;gap_mua;gap_ban;diem_mua;diem_ban\".")));
        }
        return Map.of(SHEET_SPOT, csvGrid(lines, spotHeader, curveHeader > spotHeader ? curveHeader : lines.size(), sep),
                SHEET_CURVE, csvGrid(lines, curveHeader, spotHeader > curveHeader ? spotHeader : lines.size(), sep));
    }

    /** Rows [from, to) of the CSV; row 0 of the grid is the header line. */
    private static Grid csvGrid(List<String> lines, int from, int to, String sep) {
        List<List<String>> rows = new ArrayList<>();
        for (int i = from; i < to; i++) {
            List<String> cells = new ArrayList<>();
            for (String c : lines.get(i).split(Pattern.quote(sep), -1)) {
                cells.add(c.strip().replaceAll("^\"|\"$", ""));
            }
            rows.add(cells);
        }
        return new Grid(rows, (r, c) -> "CSV dòng " + (from + r + 1) + ", cột " + (c + 1));
    }

    private static GapCurveDraft toDraft(Grid spot, Grid curve) {
        List<FieldError> errors = new ArrayList<>();
        int spotRow = firstDataRow(spot, 1);
        LocalDate date = spotRow < 0 ? null : parseDate(spot.get(spotRow, 0), spot.ref().apply(spotRow, 0), errors);
        String spotBuy = spotRow < 0 ? null : decimal(spot, spotRow, 1, SPOT, "Spot mua", errors);
        String spotSell = spotRow < 0 ? null : decimal(spot, spotRow, 2, SPOT, "Spot bán", errors);
        if (spotRow < 0) {
            errors.add(new FieldError(spot.ref().apply(1, 0), "Thiếu dòng dữ liệu ngày / spot mua / spot bán."));
        }

        List<GapRowInput> rows = new ArrayList<>();
        java.util.Set<Tenor> seen = java.util.EnumSet.noneOf(Tenor.class);
        for (int r = 1; r < curve.rows().size(); r++) {
            if (curve.blankRow(r)) {
                continue;
            }
            String code = curve.get(r, 0);
            Optional<Tenor> tenor = Tenor.fromCode(code);
            if (tenor.isEmpty()) {
                errors.add(new FieldError(curve.ref().apply(r, 0), "Kỳ hạn \"" + code + "\" không hợp lệ."));
                continue;
            }
            Tenor t = tenor.get();
            if (!seen.add(t)) {
                errors.add(new FieldError(curve.ref().apply(r, 0), "Kỳ hạn " + t.code() + " bị lặp."));
                continue;
            }
            String days = curve.get(r, 1);
            if (days != null && !days.equals(String.valueOf(t.days()))) {
                errors.add(new FieldError(curve.ref().apply(r, 1), "Số ngày của " + t.code() + " phải là " + t.days() + "."));
            }
            String gapBuy = decimal(curve, r, 2, GAP, "Gap mua", errors);
            String gapSell = decimal(curve, r, 3, GAP, "Gap bán", errors);
            String pointBuy = decimal(curve, r, 4, POINT, "Điểm mua", errors);
            String pointSell = decimal(curve, r, 5, POINT, "Điểm bán", errors);
            Basis buyBasis = basis(gapBuy, pointBuy, curve.ref().apply(r, 2), t, "mua", errors);
            Basis sellBasis = basis(gapSell, pointSell, curve.ref().apply(r, 3), t, "bán", errors);
            rows.add(new GapRowInput(t.code(), gapBuy, gapSell, pointBuy, pointSell,
                    buyBasis == null ? Basis.GAP : buyBasis, sellBasis == null ? Basis.GAP : sellBasis));
        }
        for (Tenor t : Tenor.values()) {
            if (!seen.contains(t)) {
                errors.add(new FieldError(SHEET_CURVE, "Thiếu kỳ hạn " + t.code() + "."));
            }
        }
        if (!errors.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMPORT_INVALID",
                    "File có " + errors.size() + " lỗi, chưa nạp vào bảng nháp.", errors);
        }
        rows.sort((a, b) -> Tenor.fromCode(a.tenor()).orElseThrow().compareTo(Tenor.fromCode(b.tenor()).orElseThrow()));
        return new GapCurveDraft(date, spotBuy, spotSell, rows);
    }

    private static int firstDataRow(Grid g, int from) {
        for (int r = from; r < g.rows().size(); r++) {
            if (!g.blankRow(r)) {
                return r;
            }
        }
        return -1;
    }

    /** Gap wins when both are present (documented rule); one of the two is required. */
    private static Basis basis(String gap, String point, String ref, Tenor t, String side, List<FieldError> errors) {
        if (gap != null) {
            return Basis.GAP;
        }
        if (point != null) {
            return Basis.POINT;
        }
        errors.add(new FieldError(ref, "Kỳ hạn " + t.code() + ": cần nhập gap " + side + " hoặc điểm " + side + "."));
        return null;
    }

    private static String decimal(Grid g, int r, int c, Pattern pattern, String label, List<FieldError> errors) {
        String raw = g.get(r, c);
        if (raw == null) {
            return null;
        }
        String normalized = normalizeNumber(raw);
        if (normalized == null || !pattern.matcher(normalized).matches()) {
            errors.add(new FieldError(g.ref().apply(r, c), label + " \"" + truncate(raw) + "\" không hợp lệ."));
            return null;
        }
        return normalized;
    }

    /** Accepts "1.6", "1,6", "-0,25"; rejects thousands separators and exponents. Trailing zeros are removed. */
    static String normalizeNumber(String raw) {
        String s = raw.strip().replace("\u00A0", "").replace(" ", "");
        if (s.chars().filter(ch -> ch == ',' || ch == '.').count() > 1 || s.contains("e") || s.contains("E")) {
            return null;
        }
        s = s.replace(',', '.');
        try {
            BigDecimal value = new BigDecimal(s);
            String plain = value.stripTrailingZeros().toPlainString();
            return plain.equals("-0") ? "0" : plain;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate parseDate(String raw, String ref, List<FieldError> errors) {
        if (raw == null) {
            errors.add(new FieldError(ref, "Thiếu ngày dữ liệu."));
            return null;
        }
        try {
            return raw.contains("/") ? LocalDate.parse(raw, VN_DATE) : LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            errors.add(new FieldError(ref, "Ngày \"" + truncate(raw) + "\" không hợp lệ (dd/mm/yyyy hoặc yyyy-mm-dd)."));
            return null;
        }
    }

    private static String truncate(String s) {
        return s.length() > 30 ? s.substring(0, 30) + "…" : s;
    }

    private static ApiException bad(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    // ================================================================= template

    @Override
    public byte[] template() {
        Optional<GapCurveDetail> current = gapCurveService.current();
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            header.setFont(bold);
            CellStyle dateStyle = wb.createCellStyle();
            dateStyle.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("dd/mm/yyyy"));

            Sheet spot = wb.createSheet(SHEET_SPOT);
            headerRow(spot, SPOT_HEADER, header);
            Row sr = spot.createRow(1);
            Cell dateCell = sr.createCell(0);
            dateCell.setCellValue(current.map(c -> c.version().dataDate()).orElse(LocalDate.now()));
            dateCell.setCellStyle(dateStyle);
            current.ifPresent(c -> {
                number(sr, 1, c.version().spotBuy());
                number(sr, 2, c.version().spotSell());
            });

            Sheet curve = wb.createSheet(SHEET_CURVE);
            headerRow(curve, CURVE_HEADER, header);
            Map<String, GapRowResponse> rows = current.map(c -> c.rows().stream()
                    .collect(Collectors.toMap(GapRowResponse::tenor, Function.identity()))).orElse(Map.of());
            int r = 1;
            for (Tenor t : Tenor.values()) {
                Row row = curve.createRow(r++);
                row.createCell(0).setCellValue(t.code());
                row.createCell(1).setCellValue(t.days());
                GapRowResponse existing = rows.get(t.code());
                if (existing != null) {
                    number(row, 2, existing.gapBuy());
                    number(row, 3, existing.gapSell());
                    number(row, 4, existing.pointBuy());
                    number(row, 5, existing.pointSell());
                }
            }

            Sheet help = wb.createSheet("huong_dan");
            String[] notes = {
                "Sheet ty_gia: ngày dữ liệu, spot mua, spot bán (VND / 1 USD).",
                "Sheet duong_cong_gap: 10 kỳ hạn cố định. Mỗi kỳ hạn nhập gap (%/năm) HOẶC điểm (VND) cho từng chiều mua / bán.",
                "Nếu ô gap có giá trị thì gap được dùng và điểm được tính lại: điểm = spot × gap × số ngày / 365 (làm tròn đến đồng).",
                "Muốn nhập theo điểm: xóa ô gap tương ứng; gap = điểm × 365 / (spot × số ngày), làm tròn 4 chữ số thập phân.",
                "Không dùng dấu phân cách hàng nghìn. Nạp file chỉ điền vào bảng nháp; kiểm tra cột Δ rồi bấm Cập nhật."};
            for (int i = 0; i < notes.length; i++) {
                help.createRow(i).createCell(0).setCellValue(notes[i]);
            }
            for (Sheet s : List.of(spot, curve)) {
                for (int c = 0; c < 6; c++) {
                    s.setColumnWidth(c, 14 * 256);
                }
            }
            help.setColumnWidth(0, 120 * 256);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot build gap curve template", e);
        }
    }

    private static void headerRow(Sheet sheet, String[] titles, CellStyle style) {
        Row row = sheet.createRow(0);
        for (int i = 0; i < titles.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(titles[i]);
            cell.setCellStyle(style);
        }
    }

    /** Writes a decimal string as a numeric cell; reading back uses the shortest double representation. */
    private static void number(Row row, int col, String value) {
        row.createCell(col).setCellValue(new BigDecimal(value).doubleValue());
    }
}
