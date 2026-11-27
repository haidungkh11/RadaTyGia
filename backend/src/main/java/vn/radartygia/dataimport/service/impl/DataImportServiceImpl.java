package vn.radartygia.dataimport.service.impl;

import jakarta.persistence.EntityManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.service.AuditService;
import vn.radartygia.branch.entity.Branch;
import vn.radartygia.branch.entity.BranchStatus;
import vn.radartygia.branch.entity.Region;
import vn.radartygia.branch.repository.BranchRepository;
import vn.radartygia.branch.service.BranchService;
import vn.radartygia.customer.entity.Customer;
import vn.radartygia.customer.entity.Direction;
import vn.radartygia.customer.entity.ForecastNeed;
import vn.radartygia.customer.entity.FxDeal;
import vn.radartygia.customer.entity.FxHistory;
import vn.radartygia.customer.entity.HedgePolicyOverride;
import vn.radartygia.customer.entity.Loan;
import vn.radartygia.customer.entity.ObligationType;
import vn.radartygia.customer.entity.PrincipalMode;
import vn.radartygia.customer.entity.TradeObligation;
import vn.radartygia.customer.repository.CustomerRepository;
import vn.radartygia.customer.repository.ForecastNeedRepository;
import vn.radartygia.customer.repository.FxDealRepository;
import vn.radartygia.customer.repository.FxHistoryRepository;
import vn.radartygia.customer.repository.HedgePolicyOverrideRepository;
import vn.radartygia.customer.repository.LoanRepository;
import vn.radartygia.customer.repository.TradeObligationRepository;
import vn.radartygia.dataimport.dto.ImportReport;
import vn.radartygia.dataimport.dto.ImportScope;
import vn.radartygia.dataimport.dto.SheetReport;
import vn.radartygia.dataimport.dto.SheetStatus;
import vn.radartygia.dataimport.dto.TableStatus;
import vn.radartygia.dataimport.service.DataImportService;
import vn.radartygia.refdata.entity.ListedRate;
import vn.radartygia.refdata.entity.Market;
import vn.radartygia.refdata.entity.MarketHoliday;
import vn.radartygia.refdata.repository.ListedRateRepository;
import vn.radartygia.refdata.repository.MarketHolidayRepository;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.shared.web.ApiException.FieldError;
import vn.radartygia.user.dto.UserRef;
import vn.radartygia.user.entity.Role;
import vn.radartygia.user.entity.User;
import vn.radartygia.user.service.UserService;

/**
 * Source-data workbook import (spec 4). Sheet and column codes are those of the spec (section 4.2); column order is
 * free, headers are matched case-insensitively. Parsing produces typed rows per sheet; cross-sheet checks resolve CIFs
 * against the database plus the khach_hang sheet of the same file. Nothing is written unless the whole file is valid.
 */
@Service
public class DataImportServiceImpl implements DataImportService {

    private static final int MAX_ERRORS_SHOWN = 30;

    /** Importable sheets: code → label, required columns, optional columns. Order = processing / template order. */
    record SheetDef(String code, String label, List<String> required, List<String> optional) {
        List<String> columns() {
            List<String> all = new ArrayList<>(required);
            all.addAll(optional);
            return all;
        }
    }

    static final String KHACH_HANG = "khach_hang";
    static final String NGHIA_VU = "nghia_vu_tttm";
    static final String NHU_CAU = "nhu_cau_du_kien";
    static final String KHOAN_VAY = "khoan_vay";
    static final String GIAO_DICH = "giao_dich";
    static final String LICH_SU_FX = "lich_su_fx";
    static final String CHINH_SACH = "chinh_sach";
    static final String TY_GIA_USD = "lich_su_ty_gia";
    static final String TY_GIA_EUR = "lich_su_ty_gia_eur";
    static final String NGAY_NGHI = "ngay_nghi";
    static final String CHI_NHANH = "chi_nhanh";

    static final List<SheetDef> SHEETS = List.of(
            new SheetDef(CHI_NHANH, "Chi nhánh",
                    List.of("ma_cn", "ten_cn", "trang_thai"), List.of("khu_vuc")),
            new SheetDef(KHACH_HANG, "Khách hàng",
                    List.of("cif", "ten", "phan_khuc", "rm", "ma_cn", "nguon_thu_chinh", "du_dk_vay_usd",
                            "han_muc_phai_sinh_con_usd"),
                    List.of("chi_nhanh", "han_muc_vay_nt_con_usd")),
            new SheetDef(NGHIA_VU, "Nghĩa vụ TTTM",
                    List.of("ma_khoan", "cif", "loai", "chieu", "dong_tien", "so_tien", "ngay_phat_sinh",
                            "ngay_thanh_toan"),
                    List.of("ls_upas_pct", "so_ngay_tai_tro", "lien_ket_hd", "doi_tac", "ty_gia_phat_sinh",
                            "ty_gia_ky_han_phat_sinh", "ty_gia_ke_hoach")),
            new SheetDef(NHU_CAU, "Nhu cầu dự kiến",
                    List.of("ma", "cif", "chieu", "dong_tien", "so_tien_moi_ky", "ngay_thanh_toan_trong_thang",
                            "tu_thang", "so_ky", "tan_suat_thang", "muc_chac_chan_pct"),
                    List.of("mo_ta", "ngay_khai_bao")),
            new SheetDef(KHOAN_VAY, "Khoản vay",
                    List.of("ma_khe_uoc", "cif", "dong_tien", "du_no", "lai_suat_pct", "co_so_ngay", "ngay_giai_ngan",
                            "ngay_dao_han", "ky_tra_lai_thang", "tra_goc"),
                    List.of()),
            new SheetDef(GIAO_DICH, "Giao dịch đã chốt",
                    List.of("so_deal", "cif", "san_pham", "chieu_kh", "dong_tien", "so_tien", "ngay_gd",
                            "ngay_gia_tri"),
                    List.of("ty_gia", "ref_chung_tu", "ma_de_xuat")),
            new SheetDef(LICH_SU_FX, "Lịch sử doanh số FX",
                    List.of("nam", "thang", "cif", "chieu", "loai_gd", "doanh_so_usd", "loi_nhuan_vnd"), List.of()),
            new SheetDef(CHINH_SACH, "Chính sách phòng ngừa",
                    List.of("cif", "pct_180", "pct_90", "pct_30"), List.of("ty_gia_ke_hoach", "nguong_bat_loi_pct")),
            new SheetDef(TY_GIA_USD, "Tỷ giá niêm yết USD/VND",
                    List.of("ngay", "ngan_hang_ban", "ngan_hang_mua"), List.of("nguon")),
            new SheetDef(TY_GIA_EUR, "Tỷ giá niêm yết EUR/VND",
                    List.of("ngay", "ngan_hang_mua", "ngan_hang_ban"), List.of("eurusd", "usdvnd", "nguon")),
            new SheetDef(NGAY_NGHI, "Ngày nghỉ thị trường",
                    List.of("ngay", "thi_truong"), List.of("ghi_chu")));

    /** Sheets of the spec workbook handled elsewhere (reported as ignored with the reason). */
    private static final Map<String, String> IGNORED = Map.of(
            "huong_dan", "Hướng dẫn",
            "ty_gia", "Giá giao ngay: nhập ở màn Đường cong gap lãi suất",
            "duong_cong_gap", "Đường cong gap: nạp ở màn Đường cong gap lãi suất",
            "lich_su_gap", "Lịch sử gap: không nạp (lịch sử do hệ thống lưu)",
            "tham_so", "Tham số: chưa hỗ trợ (giai đoạn sau, có duyệt)",
            "nguoi_dung", "Người dùng: tạo ở màn Người dùng");

    private final BranchRepository branches;
    private final CustomerRepository customers;
    private final TradeObligationRepository obligations;
    private final ForecastNeedRepository forecastNeeds;
    private final LoanRepository loans;
    private final FxDealRepository deals;
    private final FxHistoryRepository fxHistory;
    private final HedgePolicyOverrideRepository policies;
    private final ListedRateRepository listedRates;
    private final MarketHolidayRepository holidays;
    private final BranchService branchService;
    private final UserService userService;
    private final AuditService auditService;
    private final EntityManager entityManager;

    public DataImportServiceImpl(BranchRepository branches, CustomerRepository customers, TradeObligationRepository obligations,
            ForecastNeedRepository forecastNeeds, LoanRepository loans, FxDealRepository deals,
            FxHistoryRepository fxHistory, HedgePolicyOverrideRepository policies, ListedRateRepository listedRates,
            MarketHolidayRepository holidays, BranchService branchService, UserService userService,
            AuditService auditService, EntityManager entityManager) {
        this.branches = branches;
        this.customers = customers;
        this.obligations = obligations;
        this.forecastNeeds = forecastNeeds;
        this.loans = loans;
        this.deals = deals;
        this.fxHistory = fxHistory;
        this.policies = policies;
        this.listedRates = listedRates;
        this.holidays = holidays;
        this.branchService = branchService;
        this.userService = userService;
        this.auditService = auditService;
        this.entityManager = entityManager;
    }

    // ================================================================= API

    @Override
    @Transactional(readOnly = true)
    public ImportReport validate(MultipartFile file, ImportScope scope, String actor) {
        assertMayImport(scope, actor);
        return parse(file, scope).report(false);
    }

    @Override
    @Transactional
    public ImportReport apply(MultipartFile file, ImportScope scope, String actor) {
        assertMayImport(scope, actor);
        Parsed parsed = parse(file, scope);
        ImportReport report = parsed.report(false);
        if (report.hasErrors()) {
            List<FieldError> errors = report.sheets().stream()
                    .flatMap(s -> s.errors().stream().map(e -> new FieldError(s.sheet(), e))).toList();
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMPORT_INVALID",
                    "File có " + report.totalErrors() + " lỗi, chưa nạp phần nào.", errors);
        }
        if (parsed.loaded().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMPORT_EMPTY",
                    "File không có sheet dữ liệu nào nạp được.");
        }
        write(parsed);
        String details = parsed.loaded().stream().map(s -> s.def.code() + ": " + s.rowCount + " dòng")
                .collect(Collectors.joining("; "));
        auditService.record(AuditAction.DATA_IMPORTED, "FILE", scope.name(), truncate(parsed.fileName, 100),
                truncate("Màn " + scope.screen() + " — " + details, 1000));
        return parsed.report(true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TableStatus> status(ImportScope scope) {
        return sheetsOf(scope).stream().map(this::tableStatus).toList();
    }

    private TableStatus tableStatus(SheetDef d) {
        String currency = TY_GIA_USD.equals(d.code()) ? "USD" : TY_GIA_EUR.equals(d.code()) ? "EUR" : null;
        if (currency == null) {
            return new TableStatus(d.code(), d.label(), currentRows(d.code()));
        }
        Object[] range = listedRates.dateRange(currency).get(0);
        return new TableStatus(d.code(), d.label(), currentRows(d.code()), (LocalDate) range[0], (LocalDate) range[1]);
    }

    private static List<SheetDef> sheetsOf(ImportScope scope) {
        return SHEETS.stream().filter(d -> scope.contains(d.code())).toList();
    }

    /**
     * Branch users never import customer tables: a sheet replaces the obligation / loan rows of every branch. (The
     * permission alone is configurable, so the head-office rule is enforced here as well.)
     */
    private void assertMayImport(ImportScope scope, String actor) {
        if (scope != ImportScope.CUSTOMERS) {
            return;
        }
        boolean headOffice = userService.findRef(actor).map(UserRef::seesAllBranches).orElse(false);
        if (!headOffice) {
            throw new ApiException(HttpStatus.FORBIDDEN, "IMPORT_HEAD_OFFICE_ONLY",
                    "Chỉ Trụ sở chính được nạp Excel khách hàng (thay dữ liệu của mọi chi nhánh).");
        }
    }

    // ================================================================= parsing

    /** One worksheet row: Excel row number (1-based) and cell texts by normalised header. */
    record SheetRow(int excelRow, Map<String, String> cells) {
        String get(String column) {
            return cells.getOrDefault(column, "");
        }
    }

    /** Accumulates the outcome of one sheet. */
    static final class SheetAcc {
        final SheetDef def;
        final List<String> errors = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        int rowCount;
        int errorCount;
        final List<Object> rows = new ArrayList<>();

        SheetAcc(SheetDef def) {
            this.def = def;
        }

        void error(String message) {
            errorCount++;
            if (errors.size() < MAX_ERRORS_SHOWN) {
                errors.add(message);
            }
        }
    }

    final class Parsed {
        final String fileName;
        final Map<String, SheetAcc> sheets = new LinkedHashMap<>();
        final List<SheetReport> ignored = new ArrayList<>();

        Parsed(String fileName) {
            this.fileName = fileName;
        }

        List<SheetAcc> loaded() {
            return sheets.values().stream().filter(s -> s.errorCount == 0).toList();
        }

        ImportReport report(boolean applied) {
            List<SheetReport> list = new ArrayList<>();
            for (SheetAcc s : sheets.values()) {
                boolean upsert = KHACH_HANG.equals(s.def.code()) || CHI_NHANH.equals(s.def.code());
                Long current = upsert ? null : currentRows(s.def.code());
                list.add(new SheetReport(s.def.code(), s.def.label(), s.rowCount,
                        s.errorCount > 0 ? SheetStatus.ERROR : SheetStatus.OK, s.errorCount, List.copyOf(s.errors),
                        List.copyOf(s.warnings), current));
            }
            list.addAll(ignored);
            int total = sheets.values().stream().mapToInt(s -> s.errorCount).sum();
            return new ImportReport(fileName, list, total, applied);
        }
    }

    private Parsed parse(MultipartFile file, ImportScope scope) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        if (file.isEmpty()) {
            throw bad("IMPORT_EMPTY", "Chưa chọn file hoặc file rỗng.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw bad("IMPORT_TOO_LARGE", "File vượt quá 5 MB.");
        }
        if (!name.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw bad("IMPORT_UNSUPPORTED", "Chỉ nhận file Excel .xlsx (nhiều sheet).");
        }
        Map<String, List<SheetRow>> raw = new LinkedHashMap<>();
        Map<String, List<String>> headers = new HashMap<>();
        Parsed parsed = new Parsed(name);
        try (InputStream in = file.getInputStream(); Workbook wb = new XSSFWorkbook(in)) {
            for (Sheet sheet : wb) {
                String code = sheet.getSheetName().strip().toLowerCase(Locale.ROOT);
                if (scope.contains(code)) {
                    readSheet(sheet, code, raw, headers);
                } else {
                    String reason = ImportScope.ofSheet(code)
                            .map(other -> "Bỏ qua: nạp ở màn " + other.screen())
                            .orElseGet(() -> IGNORED.getOrDefault(code, "Sheet không thuộc mẫu nạp dữ liệu"));
                    parsed.ignored.add(new SheetReport(sheet.getSheetName(), reason, Math.max(0, sheet.getLastRowNum()),
                            SheetStatus.IGNORED, 0, List.of(), List.of(), null));
                }
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ApiException api) {
                throw api;
            }
            throw bad("IMPORT_UNREADABLE", "Không đọc được file Excel. Hãy dùng file mẫu (.xlsx).");
        }
        Context ctx = new Context(parsed);
        for (SheetDef def : sheetsOf(scope)) {
            if (!raw.containsKey(def.code())) {
                continue;
            }
            SheetAcc acc = new SheetAcc(def);
            parsed.sheets.put(def.code(), acc);
            List<String> missing = def.required().stream().filter(c -> !headers.get(def.code()).contains(c)).toList();
            if (!missing.isEmpty()) {
                acc.error("Thiếu cột bắt buộc: " + String.join(", ", missing));
                continue;
            }
            List<SheetRow> rows = raw.get(def.code());
            acc.rowCount = rows.size();
            if (rows.size() > MAX_ROWS_PER_SHEET) {
                acc.error("Quá " + MAX_ROWS_PER_SHEET + " dòng.");
                continue;
            }
            for (SheetRow row : rows) {
                ctx.parseRow(acc, row);
            }
        }
        return parsed;
    }

    private static void readSheet(Sheet sheet, String code, Map<String, List<SheetRow>> raw,
            Map<String, List<String>> headers) {
        Row headerRow = sheet.getRow(sheet.getFirstRowNum());
        List<String> header = new ArrayList<>();
        if (headerRow != null) {
            for (int c = 0; c < headerRow.getLastCellNum(); c++) {
                header.add(normalizeHeader(text(headerRow.getCell(c))));
            }
        }
        headers.put(code, header);
        List<SheetRow> rows = new ArrayList<>();
        for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            Map<String, String> cells = new HashMap<>();
            boolean any = false;
            for (int c = 0; c < header.size(); c++) {
                String value = text(row.getCell(c));
                if (!header.get(c).isEmpty() && !value.isEmpty()) {
                    cells.put(header.get(c), value);
                    any = true;
                }
            }
            if (any) {
                rows.add(new SheetRow(r + 1, cells));
            }
            if (rows.size() > MAX_ROWS_PER_SHEET) {
                break;
            }
        }
        raw.put(code, rows);
    }

    private static String normalizeHeader(String h) {
        return h.strip().toLowerCase(Locale.ROOT).replace("*", "").replace(' ', '_');
    }

    /** Cell as text: dates → ISO, numbers → plain decimal (shortest repr), formulas → cached value. */
    private static String text(Cell cell) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case STRING -> cell.getStringCellValue().strip();
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? cell.getLocalDateTimeCellValue().toLocalDate().toString()
                    : BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case BOOLEAN -> cell.getBooleanCellValue() ? "true" : "false";
            default -> "";
        };
    }

    // ================================================================= typed rows

    record BranchRow(String code, String name, Region region, BranchStatus status) {
    }

    record CustomerRow(String cif, String name, String segment, Long rmId, Branch branch, String revenueCurrency,
            boolean usdEligible, BigDecimal limit, BigDecimal loanLimit) {
    }

    record ObligationRow(String cif, TradeObligation.Values values) {
    }

    record NeedRow(String cif, String code, Direction direction, String currency, BigDecimal amount, int day,
            LocalDate startMonth, int periods, int frequency, BigDecimal certainty, String description,
            LocalDate declared) {
    }

    record LoanRow(String cif, Loan.Values values) {
    }

    record DealRow(String cif, String dealNo, String product, String side, String currency, BigDecimal amount,
            BigDecimal rate, LocalDate tradeDate, LocalDate valueDate, String ref, String proposal) {
    }

    record FxHistRow(String cif, int year, int month, String direction, String type, BigDecimal volume,
            BigDecimal profit) {
    }

    record PolicyRow(String cif, BigDecimal pct180, BigDecimal pct90, BigDecimal pct30, BigDecimal planRate) {
    }

    record RateRow(String currency, LocalDate date, BigDecimal buy, BigDecimal sell, String source) {
    }

    record HolidayRow(LocalDate date, Market market, String note) {
    }

    /** Per-file parsing state: known CIFs and per-sheet key sets for duplicate detection. */
    final class Context {
        private final Parsed parsed;
        private final Set<String> dbCifs;
        private final Set<String> fileCifs = new HashSet<>();
        private final Map<String, Set<String>> keys = new HashMap<>();
        private final Map<String, Optional<UserRef>> users = new HashMap<>();

        Context(Parsed parsed) {
            this.parsed = parsed;
            this.dbCifs = customers.findAll().stream().map(Customer::getCif).collect(Collectors.toSet());
        }

        void parseRow(SheetAcc acc, SheetRow row) {
            RowParser p = new RowParser(acc, row);
            Object result = switch (acc.def.code()) {
                case CHI_NHANH -> branch(p);
                case KHACH_HANG -> customer(p);
                case NGHIA_VU -> obligation(p);
                case NHU_CAU -> need(p);
                case KHOAN_VAY -> loan(p);
                case GIAO_DICH -> deal(p);
                case LICH_SU_FX -> fxHist(p);
                case CHINH_SACH -> policy(p);
                case TY_GIA_USD -> rate(p, "USD");
                case TY_GIA_EUR -> rate(p, "EUR");
                case NGAY_NGHI -> holiday(p);
                default -> null;
            };
            if (result != null && p.ok) {
                acc.rows.add(result);
            }
        }

        private boolean unique(RowParser p, String column, String key) {
            if (key == null) {
                return false;
            }
            if (!keys.computeIfAbsent(p.acc.def.code(), k -> new HashSet<>()).add(key)) {
                p.error(column, "trùng mã " + key + " trong sheet");
                return false;
            }
            return true;
        }

        private String knownCif(RowParser p) {
            String cif = p.req("cif", v -> CellValues.text(v, 30).toUpperCase(Locale.ROOT));
            if (cif != null && !dbCifs.contains(cif) && !fileCifs.contains(cif)) {
                p.error("cif", "khách hàng " + cif + " chưa có (thêm ở màn Khách hàng hoặc sheet khach_hang)");
                return null;
            }
            return cif;
        }

        private BranchRow branch(RowParser p) {
            String code = p.req("ma_cn", v -> {
                String c = v.strip().toUpperCase(Locale.ROOT);
                if (!c.matches("^[A-Z0-9_-]{2,20}$")) {
                    throw new IllegalArgumentException("mã 2-20 ký tự: chữ, số, _ hoặc -");
                }
                return c;
            });
            unique(p, "ma_cn", code);
            String name = p.req("ten_cn", v -> CellValues.text(v, 150));
            String regionCode = p.opt("khu_vuc", v -> oneOf(v, Map.of("bac", "BAC", "mien bac", "BAC", "miền bắc", "BAC",
                    "trung", "TRUNG", "mien trung", "TRUNG", "miền trung", "TRUNG", "nam", "NAM", "mien nam", "NAM",
                    "miền nam", "NAM"), "Miền Bắc, Miền Trung hoặc Miền Nam"));
            Region region = regionCode == null ? null : Region.valueOf(regionCode);
            BranchStatus status = p.req("trang_thai", v -> BranchStatus.valueOf(oneOf(v, Map.of("hoat_dong", "ACTIVE",
                    "hoạt động", "ACTIVE", "active", "ACTIVE", "ngung", "INACTIVE", "ngừng", "INACTIVE",
                    "inactive", "INACTIVE"), "hoat_dong hoặc ngung")));
            if (!p.ok) {
                return null;
            }
            return new BranchRow(code, name, region, status);
        }

        private CustomerRow customer(RowParser p) {
            String cif = p.req("cif", v -> CellValues.text(v, 30).toUpperCase(Locale.ROOT));
            unique(p, "cif", cif);
            String name = p.req("ten", v -> CellValues.text(v, 200));
            String segment = p.req("phan_khuc", v -> CellValues.text(v, 20));
            Branch branch = p.req("ma_cn", v -> branchService.findByCode(v.strip())
                    .filter(Branch::isActive)
                    .orElseThrow(() -> new IllegalArgumentException("chi nhánh " + v + " không có hoặc đã ngừng")));
            String rmName = p.req("rm", v -> CellValues.text(v, 50).toLowerCase(Locale.ROOT));
            Long rmId = null;
            if (rmName != null) {
                Optional<UserRef> rm = users.computeIfAbsent(rmName, userService::findRef);
                if (rm.isEmpty()) {
                    p.warn("rm", "cán bộ " + rmName + " chưa có tài khoản — để trống người phụ trách");
                } else if (rm.get().role() != Role.RM || !rm.get().active()) {
                    p.error("rm", rmName + " không phải cán bộ KDNT đang hoạt động");
                } else if (branch != null && !branch.getId().equals(rm.get().branchId())) {
                    p.error("rm", rmName + " không thuộc chi nhánh " + branch.getCode());
                } else {
                    rmId = rm.get().id();
                }
            }
            String ccy = p.req("nguon_thu_chinh", v -> CellValues.currency(v, true));
            Boolean eligible = p.req("du_dk_vay_usd", CellValues::bool);
            BigDecimal limit = p.req("han_muc_phai_sinh_con_usd", v -> CellValues.nonNegative(v, 2));
            BigDecimal loanLimit = p.opt("han_muc_vay_nt_con_usd", v -> CellValues.nonNegative(v, 2));
            if (!p.ok) {
                return null;
            }
            fileCifs.add(cif);
            return new CustomerRow(cif, name, segment, rmId, branch, ccy, eligible, limit, loanLimit);
        }

        private ObligationRow obligation(RowParser p) {
            String code = p.req("ma_khoan", v -> CellValues.text(v, 40).toUpperCase(Locale.ROOT));
            unique(p, "ma_khoan", code);
            String cif = knownCif(p);
            ObligationType type = p.req("loai", ObligationType::fromCode);
            Direction dir = p.req("chieu", Direction::fromCode);
            String ccy = p.req("dong_tien", v -> CellValues.currency(v, false));
            BigDecimal amount = p.req("so_tien", v -> CellValues.positive(v, 2));
            LocalDate issue = p.req("ngay_phat_sinh", CellValues::date);
            LocalDate pay = p.req("ngay_thanh_toan", CellValues::date);
            BigDecimal upasRate = p.opt("ls_upas_pct", v -> CellValues.nonNegative(v, 4));
            Integer days = p.opt("so_ngay_tai_tro", v -> CellValues.integer(v, 1, 3650));
            if (issue != null && pay != null && pay.isBefore(issue)) {
                p.error("ngay_thanh_toan", "trước ngày phát sinh");
            }
            if (type == ObligationType.UPAS && (upasRate == null || days == null)) {
                p.error("ls_upas_pct", "khoản UPAS cần ls_upas_pct và so_ngay_tai_tro");
            }
            String linked = p.opt("lien_ket_hd", v -> CellValues.text(v, 40));
            String counterparty = p.opt("doi_tac", v -> CellValues.text(v, 200));
            BigDecimal s0 = p.opt("ty_gia_phat_sinh", v -> CellValues.positive(v, 6));
            BigDecimal f0 = p.opt("ty_gia_ky_han_phat_sinh", v -> CellValues.positive(v, 6));
            BigDecimal plan = p.opt("ty_gia_ke_hoach", v -> CellValues.positive(v, 6));
            if (!p.ok) {
                return null;
            }
            boolean upas = type == ObligationType.UPAS;
            return new ObligationRow(cif, new TradeObligation.Values(code, type, dir, ccy, amount, issue, pay,
                    upas ? upasRate : null, upas ? days : null, linked, counterparty, s0, f0, plan));
        }

        private NeedRow need(RowParser p) {
            String code = p.req("ma", v -> CellValues.text(v, 40).toUpperCase(Locale.ROOT));
            unique(p, "ma", code);
            String cif = knownCif(p);
            Direction dir = p.req("chieu", Direction::fromCode);
            String ccy = p.req("dong_tien", v -> CellValues.currency(v, false));
            BigDecimal amount = p.req("so_tien_moi_ky", v -> CellValues.positive(v, 2));
            Integer day = p.req("ngay_thanh_toan_trong_thang", v -> CellValues.integer(v, 1, 31));
            LocalDate start = p.req("tu_thang", v -> CellValues.date(v).withDayOfMonth(1));
            Integer periods = p.req("so_ky", v -> CellValues.integer(v, 1, 120));
            Integer freq = p.req("tan_suat_thang", v -> CellValues.integer(v, 1, 12));
            BigDecimal certainty = p.req("muc_chac_chan_pct", v -> {
                BigDecimal c = CellValues.nonNegative(v, 2);
                if (c.compareTo(BigDecimal.valueOf(100)) > 0) {
                    throw new IllegalArgumentException("tối đa 100");
                }
                return c;
            });
            String desc = p.opt("mo_ta", v -> CellValues.text(v, 500));
            LocalDate declared = p.opt("ngay_khai_bao", CellValues::date);
            if (!p.ok) {
                return null;
            }
            return new NeedRow(cif, code, dir, ccy, amount, day, start, periods, freq, certainty, desc, declared);
        }

        private LoanRow loan(RowParser p) {
            String code = p.req("ma_khe_uoc", v -> CellValues.text(v, 40).toUpperCase(Locale.ROOT));
            unique(p, "ma_khe_uoc", code);
            String cif = knownCif(p);
            String ccy = p.req("dong_tien", v -> CellValues.currency(v, true));
            BigDecimal outstanding = p.req("du_no", v -> CellValues.positive(v, 2));
            BigDecimal rate = p.req("lai_suat_pct", v -> CellValues.nonNegative(v, 4));
            Integer basis = p.req("co_so_ngay", v -> {
                int b = CellValues.integer(v, 360, 365);
                if (b != 360 && b != 365) {
                    throw new IllegalArgumentException("phải là 360 hoặc 365");
                }
                return b;
            });
            LocalDate disb = p.req("ngay_giai_ngan", CellValues::date);
            LocalDate maturity = p.req("ngay_dao_han", CellValues::date);
            Integer period = p.req("ky_tra_lai_thang", v -> CellValues.integer(v, 1, 12));
            PrincipalMode mode = p.req("tra_goc", PrincipalMode::fromCode);
            if (disb != null && maturity != null && !maturity.isAfter(disb)) {
                p.error("ngay_dao_han", "phải sau ngày giải ngân");
            }
            if (!p.ok) {
                return null;
            }
            return new LoanRow(cif, new Loan.Values(code, ccy, outstanding, rate, basis, disb, maturity, period, mode));
        }

        private DealRow deal(RowParser p) {
            String no = p.req("so_deal", v -> CellValues.text(v, 40).toUpperCase(Locale.ROOT));
            unique(p, "so_deal", no);
            String cif = knownCif(p);
            String product = p.req("san_pham", v -> oneOf(v, Map.of("forward", "FORWARD", "ccs", "CCS",
                    "spot", "SPOT"), "Forward, CCS hoặc Spot"));
            String side = p.req("chieu_kh", v -> oneOf(v, Map.of("mua", "BUY", "ban", "SELL", "bán", "SELL",
                    "buy", "BUY", "sell", "SELL"), "mua hoặc ban"));
            String ccy = p.req("dong_tien", v -> CellValues.currency(v, true));
            BigDecimal amount = p.req("so_tien", v -> CellValues.positive(v, 2));
            BigDecimal rate = p.opt("ty_gia", v -> CellValues.positive(v, 6));
            LocalDate trade = p.req("ngay_gd", CellValues::date);
            LocalDate value = p.req("ngay_gia_tri", CellValues::date);
            if (trade != null && value != null && value.isBefore(trade)) {
                p.error("ngay_gia_tri", "trước ngày giao dịch");
            }
            String ref = p.opt("ref_chung_tu", v -> CellValues.text(v, 40).toUpperCase(Locale.ROOT));
            String proposal = p.opt("ma_de_xuat", v -> CellValues.text(v, 40));
            if (!p.ok) {
                return null;
            }
            return new DealRow(cif, no, product, side, ccy, amount, rate, trade, value, ref, proposal);
        }

        private FxHistRow fxHist(RowParser p) {
            Integer year = p.req("nam", v -> CellValues.integer(v, 2000, 2100));
            Integer month = p.req("thang", v -> CellValues.integer(v, 1, 12));
            String cif = knownCif(p);
            String dir = p.req("chieu", v -> oneOf(v, Map.of("mua", "BUY", "ban", "SELL", "bán", "SELL",
                    "phai_tra", "BUY", "phai_thu", "SELL", "buy", "BUY", "sell", "SELL"), "mua hoặc ban"));
            String type = p.req("loai_gd", v -> oneOf(v, Map.of("spot", "SPOT", "forward", "FORWARD"),
                    "Spot hoặc Forward"));
            BigDecimal volume = p.req("doanh_so_usd", v -> CellValues.nonNegative(v, 2));
            BigDecimal profit = p.req("loi_nhuan_vnd", v -> CellValues.decimal(v, 0));
            if (p.ok) {
                unique(p, "nam", cif + "|" + year + "|" + month + "|" + dir + "|" + type);
            }
            if (!p.ok) {
                return null;
            }
            return new FxHistRow(cif, year, month, dir, type, volume, profit);
        }

        private PolicyRow policy(RowParser p) {
            String cif = knownCif(p);
            unique(p, "cif", cif);
            Function<String, BigDecimal> pct = v -> {
                BigDecimal x = CellValues.nonNegative(v, 2);
                if (x.compareTo(BigDecimal.valueOf(100)) > 0) {
                    throw new IllegalArgumentException("tối đa 100");
                }
                return x;
            };
            BigDecimal p180 = p.req("pct_180", pct);
            BigDecimal p90 = p.req("pct_90", pct);
            BigDecimal p30 = p.req("pct_30", pct);
            BigDecimal plan = p.opt("ty_gia_ke_hoach", v -> CellValues.positive(v, 6));
            if (!p.ok) {
                return null;
            }
            return new PolicyRow(cif, p180, p90, p30, plan);
        }

        private RateRow rate(RowParser p, String currency) {
            LocalDate date = p.req("ngay", CellValues::date);
            unique(p, "ngay", date == null ? null : date.toString());
            BigDecimal buy = p.req("ngan_hang_mua", v -> CellValues.positive(v, 6));
            BigDecimal sell = p.req("ngan_hang_ban", v -> CellValues.positive(v, 6));
            if (buy != null && sell != null && sell.compareTo(buy) < 0) {
                p.error("ngan_hang_ban", "giá NH bán nhỏ hơn giá NH mua");
            }
            String source = p.opt("nguon", v -> CellValues.text(v, 100));
            if (!p.ok) {
                return null;
            }
            return new RateRow(currency, date, buy, sell, source);
        }

        private HolidayRow holiday(RowParser p) {
            LocalDate date = p.req("ngay", CellValues::date);
            Market market = p.req("thi_truong", v -> {
                try {
                    return Market.valueOf(v.strip().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("thị trường phải là VN hoặc US", e);
                }
            });
            if (date != null && market != null) {
                unique(p, "ngay", date + "|" + market);
            }
            String note = p.opt("ghi_chu", v -> CellValues.text(v, 200));
            if (!p.ok) {
                return null;
            }
            return new HolidayRow(date, market, note);
        }
    }

    private static String oneOf(String raw, Map<String, String> allowed, String expected) {
        String v = allowed.get(raw.strip().toLowerCase(Locale.ROOT));
        if (v == null) {
            throw new IllegalArgumentException("phải là " + expected + ": \"" + raw + "\"");
        }
        return v;
    }

    /** Parses the cells of one row, collecting "Dòng n, cột c: …" messages. */
    static final class RowParser {
        final SheetAcc acc;
        final SheetRow row;
        boolean ok = true;

        RowParser(SheetAcc acc, SheetRow row) {
            this.acc = acc;
            this.row = row;
        }

        <T> T req(String column, Function<String, T> parser) {
            String value = row.get(column);
            if (value.isBlank()) {
                error(column, "bắt buộc");
                return null;
            }
            return apply(column, value, parser);
        }

        <T> T opt(String column, Function<String, T> parser) {
            String value = row.get(column);
            return value.isBlank() ? null : apply(column, value, parser);
        }

        private <T> T apply(String column, String value, Function<String, T> parser) {
            try {
                return parser.apply(value);
            } catch (IllegalArgumentException e) {
                error(column, e.getMessage());
                return null;
            }
        }

        void error(String column, String message) {
            ok = false;
            acc.error("Dòng " + row.excelRow() + ", cột " + column + ": " + message);
        }

        void warn(String column, String message) {
            acc.warnings.add("Dòng " + row.excelRow() + ", cột " + column + ": " + message);
        }
    }

    // ================================================================= writing

    @SuppressWarnings("unchecked")
    private <T> List<T> rows(Parsed parsed, String code) {
        SheetAcc acc = parsed.sheets.get(code);
        return acc == null ? null : (List<T>) (List<?>) acc.rows;
    }

    private void write(Parsed parsed) {
        List<BranchRow> branchRows = rows(parsed, CHI_NHANH);
        if (branchRows != null) {
            for (BranchRow r : branchRows) {
                Branch b = branches.findByCode(r.code()).orElse(null);
                if (b == null) {
                    branches.save(new Branch(r.code(), r.name(), r.region(), r.status()));
                } else {
                    b.update(r.code(), r.name(), r.region(), r.status());
                }
            }
            branches.flush();
        }
        List<CustomerRow> customerRows = rows(parsed, KHACH_HANG);
        if (customerRows != null) {
            Map<String, Customer> existing = customers.findByCifIn(
                    customerRows.stream().map(CustomerRow::cif).toList()).stream()
                    .collect(Collectors.toMap(Customer::getCif, c -> c));
            for (CustomerRow r : customerRows) {
                Customer c = existing.getOrDefault(r.cif(), new Customer(r.cif()));
                User rm = r.rmId() == null ? null : entityManager.getReference(User.class, r.rmId());
                c.update(r.cif(), r.name(), r.segment(), r.branch(), rm, r.revenueCurrency(), r.usdEligible(),
                        r.limit(), r.loanLimit());
                customers.save(c);
            }
            customers.flush();
        }
        Map<String, Customer> byCif = customers.findAll().stream()
                .collect(Collectors.toMap(Customer::getCif, c -> c));

        List<ObligationRow> obligationRows = rows(parsed, NGHIA_VU);
        if (obligationRows != null) {
            obligations.deleteAllInBatch();
            obligations.saveAll(obligationRows.stream()
                    .map(r -> new TradeObligation(byCif.get(r.cif()), r.values())).toList());
        }
        List<NeedRow> needRows = rows(parsed, NHU_CAU);
        if (needRows != null) {
            forecastNeeds.deleteAllInBatch();
            forecastNeeds.saveAll(needRows.stream().map(r -> new ForecastNeed(r.code(), byCif.get(r.cif()),
                    r.direction(), r.currency(), r.amount(), r.day(), r.startMonth(), r.periods(), r.frequency(),
                    r.certainty(), r.description(), r.declared())).toList());
        }
        List<LoanRow> loanRows = rows(parsed, KHOAN_VAY);
        if (loanRows != null) {
            loans.deleteAllInBatch();
            loans.saveAll(loanRows.stream().map(r -> new Loan(byCif.get(r.cif()), r.values())).toList());
        }
        List<DealRow> dealRows = rows(parsed, GIAO_DICH);
        if (dealRows != null) {
            deals.deleteAllInBatch();
            deals.saveAll(dealRows.stream().map(r -> new FxDeal(r.dealNo(), byCif.get(r.cif()), r.product(),
                    r.side(), r.currency(), r.amount(), r.rate(), r.tradeDate(), r.valueDate(), r.ref(),
                    r.proposal())).toList());
        }
        List<FxHistRow> histRows = rows(parsed, LICH_SU_FX);
        if (histRows != null) {
            fxHistory.deleteAllInBatch();
            fxHistory.saveAll(histRows.stream().map(r -> new FxHistory(r.year(), r.month(), byCif.get(r.cif()),
                    r.direction(), r.type(), r.volume(), r.profit())).toList());
        }
        List<PolicyRow> policyRows = rows(parsed, CHINH_SACH);
        if (policyRows != null) {
            policies.deleteAllInBatch();
            policies.saveAll(policyRows.stream().map(r -> new HedgePolicyOverride(byCif.get(r.cif()).getId(),
                    r.pct180(), r.pct90(), r.pct30(), r.planRate())).toList());
        }
        for (String code : List.of(TY_GIA_USD, TY_GIA_EUR)) {
            List<RateRow> rateRows = rows(parsed, code);
            if (rateRows != null) {
                listedRates.deleteByCurrency(TY_GIA_USD.equals(code) ? "USD" : "EUR");
                listedRates.saveAll(rateRows.stream().map(r -> new ListedRate(r.currency(), r.date(), r.buy(),
                        r.sell(), r.source())).toList());
            }
        }
        List<HolidayRow> holidayRows = rows(parsed, NGAY_NGHI);
        if (holidayRows != null) {
            holidays.deleteAllInBatch();
            holidays.saveAll(holidayRows.stream().map(r -> new MarketHoliday(r.date(), r.market(), r.note()))
                    .toList());
        }
    }

    private long currentRows(String code) {
        return switch (code) {
            case CHI_NHANH -> branches.count();
            case KHACH_HANG -> customers.count();
            case NGHIA_VU -> obligations.count();
            case NHU_CAU -> forecastNeeds.count();
            case KHOAN_VAY -> loans.count();
            case GIAO_DICH -> deals.count();
            case LICH_SU_FX -> fxHistory.count();
            case CHINH_SACH -> policies.count();
            case TY_GIA_USD -> listedRates.countByCurrency("USD");
            case TY_GIA_EUR -> listedRates.countByCurrency("EUR");
            case NGAY_NGHI -> holidays.count();
            default -> 0;
        };
    }

    // ================================================================= template

    @Override
    @Transactional(readOnly = true)
    public byte[] template(ImportScope scope) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle bold = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            bold.setFont(font);
            writeGuide(wb, bold, scope);
            Map<Long, String> cifById = customers.findAllByOrderByCifAsc().stream()
                    .collect(Collectors.toMap(Customer::getId, Customer::getCif));
            for (SheetDef def : sheetsOf(scope)) {
                Sheet sheet = wb.createSheet(def.code());
                Row header = sheet.createRow(0);
                List<String> columns = def.columns();
                for (int c = 0; c < columns.size(); c++) {
                    Cell cell = header.createCell(c);
                    cell.setCellValue(columns.get(c));
                    cell.setCellStyle(bold);
                }
                int r = 1;
                for (List<Object> values : currentData(def.code(), cifById)) {
                    Row row = sheet.createRow(r++);
                    for (int c = 0; c < values.size(); c++) {
                        Object v = values.get(c);
                        if (v == null) {
                            continue;
                        }
                        Cell cell = row.createCell(c);
                        if (v instanceof BigDecimal d) {
                            cell.setCellValue(d.doubleValue());
                        } else if (v instanceof Integer i) {
                            cell.setCellValue(i);
                        } else {
                            cell.setCellValue(v.toString());
                        }
                    }
                }
                for (int c = 0; c < columns.size(); c++) {
                    sheet.setColumnWidth(c, 18 * 256);
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot build data template", e);
        }
    }

    private static void writeGuide(Workbook wb, CellStyle bold, ImportScope scope) {
        Sheet guide = wb.createSheet("HUONG_DAN");
        String[] lines = {
            "Mẫu nạp Excel màn " + scope.screen() + " — dữ liệu giả lập, không dùng dữ liệu khách hàng thật.",
            "Mỗi sheet là một bảng; dòng 1 là mã cột (giữ nguyên). Sheet có trong file THAY TOÀN BỘ bảng cùng tên; "
                + "sheet không có trong file được giữ nguyên.",
            "Riêng khach_hang: thêm mới hoặc cập nhật theo CIF, không xóa khách không có trong file.",
            "Một lỗi bất kỳ thì không nạp phần nào. Số: 1234.5, 2,15 hoặc 1.234,5. Ngày: yyyy-mm-dd hoặc dd/mm/yyyy.",
            "chieu: phai_tra | phai_thu. loai: UPAS | IL | ELC | DP | DA | TTr | HD. tra_goc: cuoi_ky | deu_moi_ky.",
            "rm: tên đăng nhập của cán bộ KDNT cùng chi nhánh (ma_cn). du_dk_vay_usd: Có | Không.",
            "san_pham: Forward | CCS | Spot. chieu_kh, chieu (lich_su_fx): mua | ban. loai_gd: Spot | Forward. "
                + "thi_truong: VN | US.",
            "Khách hàng, nghĩa vụ, khoản vay nạp ở màn Khách hàng; ngày nghỉ ở màn Ngày nghỉ; các bảng còn lại ở màn "
                + "Nạp dữ liệu. ty_gia, duong_cong_gap nạp ở màn Đường cong gap; chi_nhanh, nguoi_dung tạo trên màn quản trị.",
        };
        for (int i = 0; i < lines.length; i++) {
            guide.createRow(i).createCell(0).setCellValue(lines[i]);
        }
        guide.getRow(0).getCell(0).setCellStyle(bold);
        int r = lines.length + 1;
        for (SheetDef def : sheetsOf(scope)) {
            Row row = guide.createRow(r++);
            row.createCell(0).setCellValue(def.code());
            row.getCell(0).setCellStyle(bold);
            row.createCell(1).setCellValue(def.label());
            row.createCell(2).setCellValue("Bắt buộc: " + String.join(", ", def.required())
                    + (def.optional().isEmpty() ? "" : " · Không bắt buộc: " + String.join(", ", def.optional())));
        }
        guide.setColumnWidth(0, 24 * 256);
        guide.setColumnWidth(1, 26 * 256);
    }

    private List<List<Object>> currentData(String code, Map<Long, String> cifById) {
        List<List<Object>> rows = new ArrayList<>();
        switch (code) {
            case CHI_NHANH -> branches.findAllByOrderByCodeAsc().forEach(b -> rows.add(list(b.getCode(), b.getName(),
                    b.getStatus() == BranchStatus.ACTIVE ? "hoat_dong" : "ngung",
                    b.getRegion() == null ? null : b.getRegion().label())));
            case KHACH_HANG -> customers.findAllByOrderByCifAsc().forEach(c -> rows.add(list(c.getCif(), c.getName(),
                    c.getSegment(), c.getPrimaryRm() == null ? null : c.getPrimaryRm().getUsername(),
                    c.getBranch().getCode(), c.getMainRevenueCurrency(), c.isUsdLoanEligible() ? "Có" : "Không",
                    c.getDerivativeLimitUsd(), c.getBranch().getName(), c.getFxLoanLimitUsd())));
            case NGHIA_VU -> obligations.findAllByOrderByCodeAsc().forEach(o -> rows.add(list(o.getCode(),
                    o.getCustomer().getCif(), o.getType().name(), o.getDirection().code(), o.getCurrency(),
                    o.getAmount(), o.getIssueDate(), o.getPaymentDate(), o.getUpasRatePct(), o.getFinancedDays(),
                    o.getLinkedContract(), o.getCounterparty(), o.getIssueRate(), o.getIssueForwardRate(),
                    o.getPlanRate())));
            case NHU_CAU -> forecastNeeds.findAllByOrderByCodeAsc().forEach(f -> rows.add(list(f.getCode(),
                    f.getCustomer().getCif(), f.getDirection().code(), f.getCurrency(), f.getAmountPerPeriod(),
                    f.getPaymentDay(), f.getStartMonth(), f.getPeriods(), f.getFrequencyMonths(), f.getCertaintyPct(),
                    f.getDescription(), f.getDeclaredDate())));
            case KHOAN_VAY -> loans.findAllByOrderByContractCodeAsc().forEach(l -> rows.add(list(l.getContractCode(),
                    l.getCustomer().getCif(), l.getCurrency(), l.getOutstanding(), l.getRatePct(), l.getDayBasis(),
                    l.getDisbursementDate(), l.getMaturityDate(), l.getInterestPeriodMonths(),
                    l.getPrincipalMode().code())));
            case GIAO_DICH -> deals.findAllByOrderByDealNoAsc().forEach(d -> rows.add(list(d.getDealNo(),
                    d.getCustomer().getCif(), d.getProduct(), "BUY".equals(d.getCustomerSide()) ? "mua" : "ban",
                    d.getCurrency(), d.getAmount(), d.getTradeDate(), d.getValueDate(), d.getRate(),
                    d.getObligationRef(), d.getProposalRef())));
            case LICH_SU_FX -> fxHistory.findAllByOrderByYearAscMonthAscIdAsc().forEach(h -> rows.add(list(
                    h.getYear(), h.getMonth(), h.getCustomer().getCif(), "BUY".equals(h.getDirection()) ? "mua" : "ban",
                    h.getDealType(), h.getVolumeUsd(), h.getProfitVnd())));
            case CHINH_SACH -> policies.findAll().forEach(p -> rows.add(list(cifById.get(p.getCustomerId()),
                    p.getPct180(), p.getPct90(), p.getPct30(), p.getPlanRate(), null)));
            case TY_GIA_USD -> listedRates.findByCurrencyOrderByRateDateAsc("USD").forEach(r -> rows.add(list(
                    r.getRateDate(), r.getBankSell(), r.getBankBuy(), r.getSource())));
            case TY_GIA_EUR -> listedRates.findByCurrencyOrderByRateDateAsc("EUR").forEach(r -> rows.add(list(
                    r.getRateDate(), r.getBankBuy(), r.getBankSell(), null, null, r.getSource())));
            case NGAY_NGHI -> holidays.findAllByOrderByHolidayDateAscMarketAsc().forEach(h -> rows.add(list(
                    h.getHolidayDate(), h.getMarket().name(), h.getNote())));
            default -> {
                // no data
            }
        }
        return rows;
    }

    private static List<Object> list(Object... values) {
        List<Object> l = new ArrayList<>(values.length);
        for (Object v : values) {
            l.add(v instanceof LocalDate d ? d.toString() : v);
        }
        return l;
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    private static ApiException bad(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }
}
