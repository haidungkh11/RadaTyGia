package vn.radartygia.branch;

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

/** Branch catalogue and the branch rules for RM / LD_CN accounts (ADR-0008). */
@Import(TestcontainersConfigurationAccess.Config.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BranchTests {

    @Autowired
    MockMvcTester mvc;

    @Test
    void headOfficeManagesBranchesAndCodesAreUnique() {
        String admin = adminToken();
        String code = "cn" + suffix();
        MvcTestResult created = send("POST", "/api/v1/branches", admin,
                "{\"code\":\"%s\",\"name\":\"CN Hoàn Kiếm (giả lập)\",\"region\":\"BAC\",\"status\":\"ACTIVE\"}"
                        .formatted(code));
        assertThat(created).hasStatus(201).bodyJson().extractingPath("$.code").isEqualTo(code.toUpperCase());
        Integer id = json(created, "$.id");

        assertThat(send("POST", "/api/v1/branches", admin,
                "{\"code\":\"%s\",\"name\":\"Trùng\",\"status\":\"ACTIVE\"}".formatted(code)))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("BRANCH_DUPLICATE");
        assertThat(send("PUT", "/api/v1/branches/" + id, admin,
                "{\"code\":\"%s\",\"name\":\"Cũ\",\"status\":\"ACTIVE\",\"version\":99}".formatted(code)))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("BRANCH_STALE");
        assertThat(get("/api/v1/branches", admin)).hasStatusOk().bodyText().contains(code.toUpperCase());

        String kh = register();
        String khToken = token(login(kh));
        assertThat(get("/api/v1/branches", khToken)).hasStatus(403);
        assertThat(send("POST", "/api/v1/branches", khToken,
                "{\"code\":\"X%s\",\"name\":\"X\",\"status\":\"ACTIVE\"}".formatted(suffix()))).hasStatus(403);
    }

    @Test
    void branchRolesRequireAnActiveBranchAndOthersHaveNone() {
        String admin = adminToken();
        String code = "B" + suffix();
        Integer branchId = json(send("POST", "/api/v1/branches", admin,
                "{\"code\":\"%s\",\"name\":\"CN A\",\"status\":\"ACTIVE\"}".formatted(code)), "$.id");

        String kh = register();
        Integer userId = json(get("/api/v1/users?q=" + kh, admin), "$.items[0].id");
        assertThat(send("PATCH", "/api/v1/users/" + userId + "/role", admin, "{\"role\":\"LD_CN\"}"))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("BRANCH_REQUIRED");
        assertThat(send("PATCH", "/api/v1/users/" + userId + "/role", admin,
                "{\"role\":\"LD_CN\",\"branchId\":%d}".formatted(branchId)))
                .hasStatusOk().bodyJson().extractingPath("$.branchCode").isEqualTo(code);
        assertThat(get("/api/v1/users/me", token(login(kh))))
                .hasStatusOk().bodyJson().extractingPath("$.branchCode").isEqualTo(code);

        // Back to KH: the branch is cleared.
        assertThat(send("PATCH", "/api/v1/users/" + userId + "/role", admin,
                "{\"role\":\"KH\",\"branchId\":%d}".formatted(branchId)))
                .hasStatusOk().bodyJson().extractingPath("$.branchId").isNull();

        Integer version = json(get("/api/v1/branches/" + branchId, admin), "$.version");
        assertThat(send("PUT", "/api/v1/branches/" + branchId, admin,
                "{\"code\":\"%s\",\"name\":\"CN A\",\"status\":\"INACTIVE\",\"version\":%d}".formatted(code, version)))
                .hasStatusOk();
        assertThat(send("PATCH", "/api/v1/users/" + userId + "/role", admin,
                "{\"role\":\"RM\",\"branchId\":%d}".formatted(branchId)))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("BRANCH_INACTIVE");
    }

    @Test
    void permissionMatrixListsFiveRolesWithBothHeadOfficeRolesLocked() {
        MvcTestResult matrix = get("/api/v1/permissions", adminToken());
        assertThat(matrix).hasStatusOk();
        assertThat(matrix).bodyJson().extractingPath("$.roles[*].role")
                .asArray().containsExactly("TSC_NHAP", "TSC_DUYET", "RM", "LD_CN", "KH");
        assertThat(matrix).bodyJson().extractingPath("$.roles[?(@.editable == false)].role")
                .asArray().containsExactlyInAnyOrder("TSC_NHAP", "TSC_DUYET");
    }

    @Test
    void excelImportUpsertsByCodeAndNeverDeletes() throws IOException {
        String admin = adminToken();
        String keep = "K" + suffix();
        assertThat(send("POST", "/api/v1/branches", admin,
                "{\"code\":\"%s\",\"name\":\"Không có trong file\",\"status\":\"ACTIVE\"}".formatted(keep)))
                .hasStatus(201);
        String a = "A" + suffix();
        String b = "B" + suffix();
        byte[] bad = workbook(new String[][] {{a, "VietinBank A", "hoat_dong", "Miền Bắc"},
            {a, "Trùng mã", "hoat_dong", ""}, {b, "VietinBank B", "dong_cua", "Nam"}});
        MvcTestResult report = upload("/api/v1/branches/import/validate", bad, admin);
        assertThat(report).hasStatusOk().bodyJson().extractingPath("$.totalErrors").isEqualTo(2);

        byte[] good = workbook(new String[][] {{a, "VietinBank A", "hoat_dong", "Miền Bắc"},
            {b, "VietinBank B", "ngung", "nam"}});
        assertThat(upload("/api/v1/branches/import", good, admin)).hasStatusOk()
                .bodyJson().extractingPath("$.applied").isEqualTo(true);
        // Second load updates by code.
        byte[] rename = workbook(new String[][] {{a.toLowerCase(), "VietinBank A mới", "hoat_dong", "Trung"}});
        assertThat(upload("/api/v1/branches/import", rename, admin)).hasStatusOk();

        String list = get("/api/v1/branches", admin).getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(list).contains("VietinBank A mới", keep);
        assertThat((java.util.List<String>) JsonPath.read(list, "$[?(@.code == '%s')].region".formatted(a)))
                .containsExactly("TRUNG");
        assertThat((java.util.List<String>) JsonPath.read(list, "$[?(@.code == '%s')].status".formatted(b)))
                .containsExactly("INACTIVE");
        String kh = register();
        assertThat(upload("/api/v1/branches/import/validate", good, token(login(kh)))).hasStatus(403);
    }

    private static byte[] workbook(String[][] rows) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet s = wb.createSheet("chi_nhanh");
            String[] header = {"ma_cn", "ten_cn", "trang_thai", "khu_vuc"};
            Row h = s.createRow(0);
            for (int c = 0; c < header.length; c++) {
                h.createCell(c).setCellValue(header[c]);
            }
            for (int r = 0; r < rows.length; r++) {
                Row row = s.createRow(r + 1);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private MvcTestResult upload(String uri, byte[] content, String token) {
        MockMultipartFile file = new MockMultipartFile("file", "chi_nhanh.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", content);
        return mvc.post().uri(uri).multipart().file(file).header("Authorization", "Bearer " + token).exchange();
    }

    // ---------------------------------------------------------------- helpers

    private String adminToken() {
        return token(mvc.post().uri("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"testadmin\",\"password\":\"test-admin-password-123\"}").exchange());
    }

    private String register() {
        String username = "u" + suffix();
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
            case "PATCH" -> mvc.patch();
            default -> throw new IllegalArgumentException(method);
        };
        return request.uri(uri).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json).exchange();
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
