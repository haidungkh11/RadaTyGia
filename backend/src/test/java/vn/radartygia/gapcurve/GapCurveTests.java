package vn.radartygia.gapcurve;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import vn.radartygia.TestcontainersConfigurationAccess;

/**
 * Ordered because publications form a single chain (effective = latest). Dates are far in the future so they never
 * collide with other tests; each test reads the current effective id before publishing.
 */
@Import(TestcontainersConfigurationAccess.Config.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GapCurveTests {

    private static final String[][] TENORS = {
            {"ON", "1"}, {"1W", "7"}, {"2W", "14"}, {"3W", "21"}, {"1M", "30"},
            {"2M", "61"}, {"3M", "91"}, {"6M", "182"}, {"9M", "273"}, {"1Y", "365"}};

    @Autowired
    MockMvcTester mvc;

    @Test
    @Order(1)
    void publishFirstSessionDerivesPointsAndGaps() {
        String admin = adminToken();
        Integer basedOn = currentId(admin);
        MvcTestResult created = send("POST", "/api/v1/gap-curves", admin,
                request("2090-01-10", "25733", "25740", basedOn, "2.25", "2.7", null));
        assertThat(created).hasStatus(201);
        // 1Y buy: 25733 × 2.25% × 365/365 = 578.99 → 579
        assertThat(created).bodyJson().extractingPath("$.rows[9].pointBuy").isEqualTo("579");
        assertThat(created).bodyJson().extractingPath("$.rows[9].pointSell").isEqualTo("695");
        assertThat(created).bodyJson().extractingPath("$.rows[0].tenor").isEqualTo("ON");
        assertThat(created).bodyJson().extractingPath("$.version.createdBy").isEqualTo("testadmin");

        // Points as basis: 3W buy 26 points → gap 1.7561 %/năm.
        Integer first = json(created, "$.version.id");
        MvcTestResult second = send("POST", "/api/v1/gap-curves", admin,
                request("2090-01-10", "25733", "25740", first, "2.25", "2.7", "26"));
        assertThat(second).hasStatus(201);
        assertThat(second).bodyJson().extractingPath("$.rows[3].gapBuy").isEqualTo("1.7561");
        assertThat(second).bodyJson().extractingPath("$.rows[3].buyBasis").isEqualTo("POINT");
        // Δ vs the previous session: 3W buy 1.7561 vs 2.25 → -49.39 bp (alert); others unchanged.
        assertThat(second).bodyJson().extractingPath("$.rows[3].deltaBuy.bp").isEqualTo("-49.39");
        assertThat(second).bodyJson().extractingPath("$.rows[3].deltaBuy.alert").isEqualTo(true);
        assertThat(second).bodyJson().extractingPath("$.rows[0].deltaBuy.bp").isEqualTo("0");

        assertThat(get("/api/v1/gap-curves/current", admin))
                .hasStatusOk().bodyJson().extractingPath("$.current.version.id").isEqualTo(json(second, "$.version.id"));
        assertThat(get("/api/v1/audit-events?action=GAP_CURVE_UPDATED", admin)).hasStatusOk().bodyText().contains("USD/VND 2090-01-10");
    }

    @Test
    @Order(2)
    void rejectsStaleBaseEarlierDateAndBadRows() {
        String admin = adminToken();
        Integer current = currentId(admin);
        assertThat(send("POST", "/api/v1/gap-curves", admin, request("2090-01-11", "25733", "25740", 1, "2", "2.5", null)))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("GAP_CURVE_STALE");
        assertThat(send("POST", "/api/v1/gap-curves", admin, request("2090-01-09", "25733", "25740", current, "2", "2.5", null)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("DATE_BEFORE_EFFECTIVE");
        assertThat(send("POST", "/api/v1/gap-curves", admin, request("2090-01-11", "25740", "25733", current, "2", "2.5", null)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("INVALID_SPOT");
        assertThat(send("POST", "/api/v1/gap-curves", admin, request("2090-01-11", "25733", "25740", current, "2.12345", "2.5", null)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        String nineRows = request("2090-01-11", "25733", "25740", current, "2", "2.5", null)
                .replace("{\"tenor\":\"1Y\"", "{\"tenor\":\"ON\"");
        assertThat(send("POST", "/api/v1/gap-curves", admin, nineRows))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("GAP_CURVE_INVALID");
    }

    @Test
    @Order(3)
    void importXlsxFillsDraftWithoutSaving() throws Exception {
        String admin = adminToken();
        Integer before = currentId(admin);
        byte[] xlsx = workbook("2090-02-01", 25750.5, 25760, true);
        MvcTestResult draft = upload(admin, "gap.xlsx", xlsx);
        assertThat(draft).hasStatusOk();
        assertThat(draft).bodyJson().extractingPath("$.dataDate").isEqualTo("2090-02-01");
        assertThat(draft).bodyJson().extractingPath("$.spotBuy").isEqualTo("25750.5");
        assertThat(draft).bodyJson().extractingPath("$.rows[0].gapBuy").isEqualTo("1.6");
        assertThat(draft).bodyJson().extractingPath("$.rows[0].buyBasis").isEqualTo("GAP");
        // Row 1W has only points on the sell side → POINT basis.
        assertThat(draft).bodyJson().extractingPath("$.rows[1].sellBasis").isEqualTo("POINT");
        assertThat(draft).bodyJson().extractingPath("$.rows[1].pointSell").isEqualTo("10");
        assertThat(currentId(admin)).isEqualTo(before);

        MvcTestResult bad = upload(admin, "gap.xlsx", workbook("2090-02-01", 25750.5, 25760, false));
        assertThat(bad).hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("IMPORT_INVALID");
        assertThat(bad).bodyText().contains("duong_cong_gap!");
        assertThat(upload(admin, "gap.txt", "x".getBytes(StandardCharsets.UTF_8)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("IMPORT_UNSUPPORTED");
        assertThat(upload(admin, "gap.xlsx", "not a workbook".getBytes(StandardCharsets.UTF_8)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("IMPORT_UNREADABLE");
    }

    @Test
    @Order(4)
    void importCsvWithSemicolonsAndDecimalComma() {
        String admin = adminToken();
        StringBuilder csv = new StringBuilder("\uFEFFngay;spot_mua;spot_ban\n01/03/2090;25733;25740\n\n");
        csv.append("ky_han;so_ngay;gap_mua;gap_ban;diem_mua;diem_ban\n");
        for (String[] t : TENORS) {
            csv.append(t[0]).append(';').append(t[1]).append(";1,6;2;;\n");
        }
        MvcTestResult draft = upload(admin, "gap.csv", csv.toString().getBytes(StandardCharsets.UTF_8));
        assertThat(draft).hasStatusOk();
        assertThat(draft).bodyJson().extractingPath("$.dataDate").isEqualTo("2090-03-01");
        assertThat(draft).bodyJson().extractingPath("$.rows[9].gapBuy").isEqualTo("1.6");
    }

    @Test
    @Order(5)
    void templateRoundTripsThroughImport() throws Exception {
        String admin = adminToken();
        MvcTestResult template = get("/api/v1/gap-curves/template", admin);
        assertThat(template).hasStatusOk().hasContentType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        byte[] bytes = template.getResponse().getContentAsByteArray();
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(wb.getSheet("ty_gia")).isNotNull();
            assertThat(wb.getSheet("duong_cong_gap").getRow(10).getCell(0).getStringCellValue()).isEqualTo("1Y");
        }
        MvcTestResult draft = upload(admin, "mau.xlsx", bytes);
        assertThat(draft).hasStatusOk();
        assertThat(draft).bodyJson().extractingPath("$.rows[3].gapBuy").isEqualTo("1.7561");
    }

    @Test
    @Order(6)
    void spotSuggestionFromCostPrice() {
        String admin = adminToken();
        assertThat(send("POST", "/api/v1/cost-prices", admin, """
                {"baseCurrency":"USD","dataDate":"2090-04-01","bankBuyPrice":"25800","bankSellPrice":"25810.5"}"""))
                .hasStatus(201);
        MvcTestResult s = get("/api/v1/gap-curves/spot-suggestion?date=2090-04-01", admin);
        assertThat(s).hasStatusOk().bodyJson().extractingPath("$.spotSell").isEqualTo("25810.500000");
        assertThat(get("/api/v1/gap-curves/spot-suggestion?date=2090-04-02", admin)).hasStatus(404);
    }

    @Test
    @Order(7)
    void permissionsKhNoneCnViewOnly() throws Exception {
        String admin = adminToken();
        String user = register();
        String kh = token(login(user));
        assertThat(get("/api/v1/gap-curves/current", kh)).hasStatus(403);
        Integer id = json(get("/api/v1/users?q=" + user, admin), "$.items[0].id");
        // CN became RM (ADR-0008): RM needs a branch.
        String branchCode = "B" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        Integer branchId = com.jayway.jsonpath.JsonPath.read(send("POST", "/api/v1/branches", admin,
                "{\"code\":\"" + branchCode + "\",\"name\":\"CN test\",\"status\":\"ACTIVE\"}")
                .getResponse().getContentAsString(), "$.id");
        assertThat(send("PATCH", "/api/v1/users/" + id + "/role", admin,
                "{\"role\":\"RM\",\"branchId\":" + branchId + "}")).hasStatusOk();
        String cn = token(login(user));
        assertThat(get("/api/v1/gap-curves/current", cn)).hasStatusOk();
        assertThat(get("/api/v1/gap-curves", cn)).hasStatusOk();
        assertThat(send("POST", "/api/v1/gap-curves", cn, request("2090-05-01", "25733", "25740", null, "2", "2.5", null)))
                .hasStatus(403);
        assertThat(upload(cn, "gap.csv", "x".getBytes(StandardCharsets.UTF_8))).hasStatus(403);
    }

    @Test
    @Order(8)
    void dailySeriesUsesLastSessionPerDayWithDeltaVsPreviousDay() {
        String admin = adminToken();
        // Effective before this test = the 2nd session of 2090-01-10 (two sessions that day, see test 1).
        Integer lastOfJan10 = currentId(admin);
        MvcTestResult june1 = send("POST", "/api/v1/gap-curves", admin,
                request("2090-06-01", "25733", "25740", lastOfJan10, "2.5", "2.7", null));
        assertThat(june1).hasStatus(201);
        assertThat(send("POST", "/api/v1/gap-curves", admin,
                request("2090-06-03", "25733", "25740", json(june1, "$.version.id"), "2.9", "2.6", null)))
                .hasStatus(201);

        MvcTestResult s = get("/api/v1/gap-curves/series?tenor=1m&from=2090-01-01&to=2090-06-30", admin);
        assertThat(s).hasStatusOk().bodyJson().extractingPath("$.tenor").isEqualTo("1M");
        assertThat(s).bodyJson().extractingPath("$.days").isEqualTo(30);
        assertThat((Integer) json(s, "$.points.length()")).isEqualTo(3);
        assertThat(s).bodyJson().extractingPath("$.points[0].dataDate").isEqualTo("2090-01-10");
        assertThat(s).bodyJson().extractingPath("$.points[0].versionId").isEqualTo(lastOfJan10);
        assertThat(s).bodyJson().extractingPath("$.points[0].gapBuy").isEqualTo("2.2500");
        assertThat(s).bodyJson().extractingPath("$.points[0].deltaBuy").isNull();
        // 2.25 → 2.5: +25 bp (below the 30 bp alert); sell 2.7 unchanged.
        assertThat(s).bodyJson().extractingPath("$.points[1].deltaBuy.bp").isEqualTo("25");
        assertThat(s).bodyJson().extractingPath("$.points[1].deltaBuy.alert").isEqualTo(false);
        assertThat(s).bodyJson().extractingPath("$.points[1].deltaSell.bp").isEqualTo("0");
        // 2.5 → 2.9: +40 bp (alert); sell 2.7 → 2.6: -10 bp.
        assertThat(s).bodyJson().extractingPath("$.points[2].gapBuy").isEqualTo("2.9000");
        assertThat(s).bodyJson().extractingPath("$.points[2].deltaBuy.bp").isEqualTo("40");
        assertThat(s).bodyJson().extractingPath("$.points[2].deltaBuy.alert").isEqualTo(true);
        assertThat(s).bodyJson().extractingPath("$.points[2].deltaSell.bp").isEqualTo("-10");
        assertThat(s).bodyJson().extractingPath("$.points[2].spotBuy").isEqualTo("25733.000000");

        // The previous day before the range still gives the first point's Δ.
        MvcTestResult narrow = get("/api/v1/gap-curves/series?tenor=1M&from=2090-06-02&to=2090-06-30", admin);
        assertThat((Integer) json(narrow, "$.points.length()")).isEqualTo(1);
        assertThat(narrow).bodyJson().extractingPath("$.points[0].deltaBuy.bp").isEqualTo("40");

        assertThat(get("/api/v1/gap-curves/series?tenor=5Y&from=2090-06-01&to=2090-06-30", admin))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("INVALID_TENOR");
        assertThat(get("/api/v1/gap-curves/series?tenor=1M&from=2090-06-30&to=2090-06-01", admin))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("INVALID_DATE_RANGE");
        assertThat(get("/api/v1/gap-curves/series?tenor=1M&from=2090-01-01&to=2091-01-02", admin))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("DATE_RANGE_TOO_LONG");
        assertThat(get("/api/v1/gap-curves/series?tenor=1M&from=2090-01-01&to=2091-01-01", admin)).hasStatusOk();

        assertThat(get("/api/v1/cost-prices/currencies", admin)).hasStatusOk().bodyText().contains("\"USD\"");
        String kh = token(login(register()));
        assertThat(get("/api/v1/gap-curves/series?tenor=1M&from=2090-06-01&to=2090-06-30", kh)).hasStatus(403);
        assertThat(get("/api/v1/cost-prices/currencies", kh)).hasStatus(403);
    }

    // ---------------------------------------------------------------- helpers

    /** All tenors with the same buy/sell gap; optionally 3W buy given as points instead. */
    private static String request(String date, String spotBuy, String spotSell, Integer basedOn, String gapBuy,
            String gapSell, String points3wBuy) {
        StringBuilder rows = new StringBuilder();
        for (String[] t : TENORS) {
            boolean byPoints = points3wBuy != null && t[0].equals("3W");
            if (!rows.isEmpty()) {
                rows.append(',');
            }
            rows.append("{\"tenor\":\"").append(t[0]).append('"')
                    .append(",\"gapBuy\":").append(byPoints ? "null" : "\"" + gapBuy + "\"")
                    .append(",\"pointBuy\":").append(byPoints ? "\"" + points3wBuy + "\"" : "null")
                    .append(",\"gapSell\":\"").append(gapSell).append("\",\"pointSell\":null")
                    .append(",\"buyBasis\":\"").append(byPoints ? "POINT" : "GAP").append("\",\"sellBasis\":\"GAP\"}");
        }
        return "{\"dataDate\":\"%s\",\"spotBuy\":\"%s\",\"spotSell\":\"%s\",\"basedOnVersionId\":%s,\"rows\":[%s]}"
                .formatted(date, spotBuy, spotSell, basedOn == null ? "null" : basedOn, rows);
    }

    private static byte[] workbook(String isoDate, double spotBuy, double spotSell, boolean valid) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet s = wb.createSheet("ty_gia");
            s.createRow(0).createCell(0).setCellValue("ngay");
            Row r = s.createRow(1);
            r.createCell(0).setCellValue(isoDate);
            r.createCell(1).setCellValue(spotBuy);
            r.createCell(2).setCellValue(spotSell);
            Sheet c = wb.createSheet("duong_cong_gap");
            c.createRow(0).createCell(0).setCellValue("ky_han");
            int i = 1;
            for (String[] t : TENORS) {
                Row row = c.createRow(i++);
                row.createCell(0).setCellValue(t[0]);
                row.createCell(1).setCellValue(Integer.parseInt(t[1]));
                row.createCell(2).setCellValue(1.6);
                if (t[0].equals("1W")) {
                    row.createCell(5).setCellValue(10); // sell by points
                } else {
                    row.createCell(3).setCellValue(valid ? 2 : 2.123456);
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private MvcTestResult upload(String token, String filename, byte[] content) {
        MockMultipartFile file = new MockMultipartFile("file", filename, "application/octet-stream", content);
        return mvc.post().uri("/api/v1/gap-curves/import").multipart().file(file)
                .header("Authorization", "Bearer " + token).exchange();
    }

    private Integer currentId(String token) {
        List<Object> ids = JsonPath.read(body(get("/api/v1/gap-curves?size=1", token)), "$.items[*].id");
        return ids.isEmpty() ? null : (Integer) ids.get(0);
    }

    private String adminToken() {
        return token(mvc.post().uri("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"testadmin\",\"password\":\"test-admin-password-123\"}").exchange());
    }

    private String register() {
        String username = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        assertThat(mvc.post().uri("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"%s","email":"%s@example.test","password":"password-123","fullName":"Khách"}
                """.formatted(username, username))).hasStatus(201);
        return username;
    }

    private MvcTestResult login(String username) {
        return mvc.post().uri("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"password-123\"}".formatted(username)).exchange();
    }

    private MvcTestResult get(String uri, String token) {
        return mvc.get().uri(uri).header("Authorization", "Bearer " + token).exchange();
    }

    private MvcTestResult send(String method, String uri, String token, String json) {
        var request = switch (method) {
            case "POST" -> mvc.post();
            case "PATCH" -> mvc.patch();
            default -> throw new IllegalArgumentException(method);
        };
        return request.uri(uri).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private static String token(MvcTestResult result) {
        return json(result, "$.accessToken");
    }

    private static String body(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static <T> T json(MvcTestResult result, String path) {
        return JsonPath.read(body(result), path);
    }
}
