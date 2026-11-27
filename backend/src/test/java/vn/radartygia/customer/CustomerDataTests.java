package vn.radartygia.customer;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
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

/** Customers, trade obligations, loans, branch scoping (spec 3.4) and the source-data workbook import (spec 4.3). */
@Import(TestcontainersConfigurationAccess.Config.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CustomerDataTests {

    @Autowired
    MockMvcTester mvc;

    @Test
    void manualEntryIsScopedByBranch() {
        String admin = adminToken();
        Fixture a = branchWithRm(admin);
        Fixture b = branchWithRm(admin);
        String cif = "KH" + suffix();

        MvcTestResult created = send("POST", "/api/v1/customers", admin, customerJson(cif, a.branchId, a.rmId));
        assertThat(created).hasStatus(201).bodyJson().extractingPath("$.primaryRmUsername").isEqualTo(a.rm);
        Integer customerId = json(created, "$.id");
        assertThat(send("POST", "/api/v1/customers", admin, customerJson(cif, a.branchId, a.rmId)))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("CUSTOMER_DUPLICATE");
        // An RM of another branch cannot be the primary RM.
        assertThat(send("POST", "/api/v1/customers", admin, customerJson("X" + cif, a.branchId, b.rmId)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("INVALID_PRIMARY_RM");

        // UPAS obligation: A = 1.000.000 × (1 + 4,2% × 210 / 360) = 1.024.500 (spec 7).
        String code = "IL-" + suffix();
        MvcTestResult obligation = send("POST", "/api/v1/customers/" + customerId + "/obligations", admin, """
                {"code":"%s","type":"UPAS","direction":"PAY","currency":"USD","amount":"1000000",
                 "issueDate":"2026-09-29","paymentDate":"2026-12-15","upasRatePct":"4.2","financedDays":210,
                 "counterparty":"Ningbo Chem Co."}""".formatted(code));
        assertThat(obligation).hasStatus(201).bodyJson().extractingPath("$.obligation").isEqualTo("1024500.00");
        assertThat(send("POST", "/api/v1/customers/" + customerId + "/obligations", admin, """
                {"code":"X%s","type":"UPAS","direction":"PAY","currency":"USD","amount":"1000",
                 "issueDate":"2026-09-29","paymentDate":"2026-12-15"}""".formatted(code)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("UPAS_TERMS_REQUIRED");
        assertThat(send("POST", "/api/v1/customers/" + customerId + "/obligations", admin, """
                {"code":"Y%s","type":"IL","direction":"PAY","currency":"VND","amount":"1000",
                 "issueDate":"2026-09-29","paymentDate":"2026-12-15"}""".formatted(code)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CURRENCY");

        assertThat(send("POST", "/api/v1/customers/" + customerId + "/loans", admin, """
                {"contractCode":"KV-%s","currency":"USD","outstanding":"2000000","ratePct":"5","dayBasis":365,
                 "disbursementDate":"2026-11-25","maturityDate":"2027-04-25","interestPeriodMonths":1,
                 "principalMode":"BULLET"}""".formatted(suffix()))).hasStatus(201);

        // Same-branch RM sees the customer, other-branch RM gets 403, customers (KH) have no access.
        String rmA = token(login(a.rm));
        assertThat(get("/api/v1/customers/" + customerId, rmA)).hasStatusOk();
        assertThat(get("/api/v1/customers/" + customerId + "/obligations", rmA)).hasStatusOk()
                .bodyText().contains(code);
        String rmB = token(login(b.rm));
        assertThat(get("/api/v1/customers/" + customerId, rmB))
                .hasStatus(403).bodyJson().extractingPath("$.code").isEqualTo("CUSTOMER_OUT_OF_BRANCH");
        assertThat(get("/api/v1/customers?q=" + cif, rmB)).hasStatusOk()
                .bodyJson().extractingPath("$.totalItems").isEqualTo(0);
        // RM has view rights only by default.
        assertThat(send("DELETE", "/api/v1/customers/" + customerId, rmA, null)).hasStatus(403);
        assertThat(get("/api/v1/customers", token(login(register())))).hasStatus(403);

        assertThat(send("DELETE", "/api/v1/customers/" + customerId, admin, null)).hasStatus(204);
        assertThat(get("/api/v1/audit-events?action=CUSTOMER_DELETED", admin)).hasStatusOk().bodyText().contains(cif);
    }

    @Test
    void workbookImportIsAllOrNothing() throws IOException {
        String admin = adminToken();
        Fixture a = branchWithRm(admin);
        String cif = "IMP" + suffix();

        // Invalid file: unknown CIF in nghia_vu_tttm and a bad date → nothing is written.
        byte[] bad = workbook(cif, a, "KHONG-CO", "2026-02-31");
        MvcTestResult report = upload("/api/v1/customers/import/validate", bad, admin);
        assertThat(report).hasStatusOk().bodyJson().extractingPath("$.totalErrors").isEqualTo(2);
        assertThat(upload("/api/v1/customers/import", bad, admin))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("IMPORT_INVALID");
        assertThat(get("/api/v1/customers?q=" + cif, admin)).bodyJson().extractingPath("$.totalItems").isEqualTo(0);

        // Valid file: customer upserted, obligations replaced, ignored sheet reported.
        byte[] good = workbook(cif, a, cif, "2026-12-15");
        MvcTestResult applied = upload("/api/v1/customers/import", good, admin);
        assertThat(applied).hasStatusOk().bodyJson().extractingPath("$.applied").isEqualTo(true);
        assertThat(applied).bodyText().contains("IGNORED");
        Integer id = json(get("/api/v1/customers?q=" + cif, admin), "$.items[0].id");
        assertThat(get("/api/v1/customers/" + id + "/obligations", admin)).hasStatusOk()
                .bodyJson().extractingPath("$[0].amount").isEqualTo("300000.50");
        // Customer tables are no longer handled on the "Nạp dữ liệu" screen.
        MvcTestResult central = upload("/api/v1/data-import/validate", good, admin);
        assertThat(central).hasStatusOk().bodyJson().extractingPath("$.totalErrors").isEqualTo(0);
        assertThat(central).bodyText().contains("nạp ở màn Khách hàng");
        assertThat(upload("/api/v1/data-import", good, admin))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("IMPORT_EMPTY");
        assertThat(get("/api/v1/data-import/status", admin)).hasStatusOk().bodyText().doesNotContain("khach_hang");
        assertThat(mvc.get().uri("/api/v1/customers/import/template").header("Authorization", "Bearer " + admin))
                .hasStatusOk().hasContentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(upload("/api/v1/customers/import/validate", good, token(login(a.rm)))).hasStatus(403);
    }

    @Test
    void listedRatesShowTheirDateRangeInTheStatus() throws IOException {
        String admin = adminToken();
        byte[] file;
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet s = wb.createSheet("lich_su_ty_gia");
            String[][] rows = {{"ngay", "ngan_hang_ban", "ngan_hang_mua"}, {"29/09/2026", "26154", "26004"},
                {"2026-10-01", "25952", "25802"}};
            for (int r = 0; r < rows.length; r++) {
                Row row = s.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }
            wb.write(out);
            file = out.toByteArray();
        }
        assertThat(upload("/api/v1/data-import", file, admin)).hasStatusOk();
        MvcTestResult status = get("/api/v1/data-import/status", admin);
        assertThat(status).hasStatusOk().bodyJson().extractingPath("$[?(@.sheet == 'lich_su_ty_gia')].fromDate")
                .asArray().containsExactly("2026-09-29");
        assertThat(status).bodyJson().extractingPath("$[?(@.sheet == 'lich_su_ty_gia')].toDate")
                .asArray().containsExactly("2026-10-01");
        assertThat(status).bodyJson().extractingPath("$[?(@.sheet == 'giao_dich')].fromDate")
                .asArray().containsExactly((Object) null);
    }

    // ---------------------------------------------------------------- helpers

    private record Fixture(Integer branchId, String rm, Integer rmId) {
    }

    private Fixture branchWithRm(String admin) {
        Integer branchId = json(send("POST", "/api/v1/branches", admin,
                "{\"code\":\"T%s\",\"name\":\"CN test\",\"status\":\"ACTIVE\"}".formatted(suffix())), "$.id");
        String rm = "rm" + suffix().toLowerCase();
        MvcTestResult created = send("POST", "/api/v1/users", admin, """
                {"username":"%s","email":"%s@example.test","password":"password-123","fullName":"Cán bộ",
                 "role":"RM","branchId":%d}""".formatted(rm, rm, branchId));
        assertThat(created).hasStatus(201);
        return new Fixture(branchId, rm, json(created, "$.id"));
    }

    private String branchCode(Integer branchId) {
        return json(get("/api/v1/branches/" + branchId, adminToken()), "$.code");
    }

    private byte[] workbook(String cif, Fixture f, String obligationCif, String paymentDate) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            rows(wb.createSheet("khach_hang"),
                    new String[] {"cif", "ten", "phan_khuc", "rm", "ma_cn", "nguon_thu_chinh", "du_dk_vay_usd",
                        "han_muc_phai_sinh_con_usd"},
                    new String[] {cif, "CTCP Thử nghiệm (giả lập)", "SME", f.rm, branchCode(f.branchId), "VND", "Có",
                        "5.000.000"});
            rows(wb.createSheet("nghia_vu_tttm"),
                    new String[] {"ma_khoan", "cif", "loai", "chieu", "dong_tien", "so_tien", "ngay_phat_sinh",
                        "ngay_thanh_toan"},
                    new String[] {"ELC-" + cif, obligationCif, "ELC", "phai_thu", "USD", "300000,50", "01/10/2026",
                        paymentDate});
            rows(wb.createSheet("tham_so"), new String[] {"khoa", "gia_tri"}, new String[] {"nim_san", "10"});
            wb.write(out);
            return out.toByteArray();
        }
    }

    private static void rows(Sheet sheet, String[] header, String[] values) {
        Row h = sheet.createRow(0);
        Row r = sheet.createRow(1);
        for (int i = 0; i < header.length; i++) {
            h.createCell(i).setCellValue(header[i]);
            r.createCell(i).setCellValue(values[i]);
        }
    }

    private MvcTestResult upload(String uri, byte[] content, String token) {
        MockMultipartFile file = new MockMultipartFile("file", "du_lieu.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", content);
        return mvc.post().uri(uri).multipart().file(file).header("Authorization", "Bearer " + token).exchange();
    }

    private static String customerJson(String cif, Integer branchId, Integer rmId) {
        return """
                {"cif":"%s","name":"CTCP Hóa chất (giả lập)","segment":"SME","branchId":%d,"primaryRmId":%d,
                 "mainRevenueCurrency":"VND","usdLoanEligible":true,"derivativeLimitUsd":"5000000"}"""
                .formatted(cif, branchId, rmId);
    }

    private String adminToken() {
        return token(mvc.post().uri("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"testadmin\",\"password\":\"test-admin-password-123\"}").exchange());
    }

    private String register() {
        String username = "u" + suffix().toLowerCase();
        assertThat(mvc.post().uri("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"%s","email":"%s@example.test","password":"password-123","fullName":"Khách hàng"}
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
            case "PUT" -> mvc.put();
            case "DELETE" -> mvc.delete();
            default -> throw new IllegalArgumentException(method);
        };
        var spec = request.uri(uri).header("Authorization", "Bearer " + token);
        if (json != null) {
            spec = spec.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return spec.exchange();
    }

    private static String token(MvcTestResult result) {
        return json(result, "$.accessToken");
    }

    private static <T> T json(MvcTestResult result, String path) {
        try {
            return JsonPath.read(result.getResponse().getContentAsString(), path);
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String suffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
