package vn.radartygia.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import vn.radartygia.TestcontainersConfigurationAccess;

@Import(TestcontainersConfigurationAccess.Config.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserManagementTests {

    private static final String DEFAULT_KH = "[\"DASHBOARD_VIEW\"]";

    @Autowired
    MockMvcTester mvc;

    @Test
    void loginAndMeExposeEffectivePermissions() {
        MvcTestResult admin = login("testadmin", "test-admin-password-123");
        List<String> adminPerms = json(admin, "$.user.permissions");
        assertThat(adminPerms).contains("USER_VIEW", "ROLE_PERMISSION_MANAGE", "AUDIT_VIEW");

        String kh = register();
        String token = token(login(kh, "password-123"));
        List<String> khPerms = json(get("/api/v1/users/me", token), "$.permissions");
        assertThat(khPerms).containsExactlyInAnyOrder("DASHBOARD_VIEW");
    }

    @Test
    void tscCreatesSearchesUpdatesLocksAndUnlocks() {
        String admin = adminToken();
        String username = unique();
        Integer branchId = json(send("POST", "/api/v1/branches", admin, """
                {"code":"%s","name":"CN thử nghiệm","status":"ACTIVE"}""".formatted(username.substring(0, 10))),
                "$.id");
        MvcTestResult created = send("POST", "/api/v1/users", admin, """
                {"username":"%s","email":"%s@example.test","password":"password-123","fullName":"Chi Nhánh A",
                 "role":"RM","branchId":%d}
                """.formatted(username, username, branchId));
        assertThat(created).hasStatus(201).bodyJson().extractingPath("$.role").isEqualTo("RM");
        Integer id = json(created, "$.id");

        assertThat(get("/api/v1/users?q=" + username + "&role=RM", admin))
                .hasStatusOk().bodyJson().extractingPath("$.totalItems").isEqualTo(1);
        assertThat(get("/api/v1/users?q=%25", admin))
                .hasStatusOk().bodyJson().extractingPath("$.totalItems").isEqualTo(0);
        assertThat(get("/api/v1/users?sort=passwordHash,asc", admin)).hasStatus(400);

        assertThat(send("PATCH", "/api/v1/users/" + id, admin, """
                {"fullName":"Chi Nhánh B","email":"%s-new@example.test"}""".formatted(username)))
                .hasStatusOk().bodyJson().extractingPath("$.fullName").isEqualTo("Chi Nhánh B");

        String userToken = token(login(username, "password-123"));
        assertThat(get("/api/v1/users/me", userToken)).hasStatusOk();

        assertThat(send("POST", "/api/v1/users/" + id + "/lock", admin, null))
                .hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("DISABLED");
        // Takes effect immediately for the existing access token, and login is refused.
        assertThat(get("/api/v1/users/me", userToken)).hasStatus(401);
        assertThat(login(username, "password-123")).hasStatus(401);

        assertThat(send("POST", "/api/v1/users/" + id + "/unlock", admin, null))
                .hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("ACTIVE");
        assertThat(send("POST", "/api/v1/users/" + id + "/reset-password", admin, """
                {"newPassword":"brand-new-pass"}""")).hasStatus(204);
        assertThat(login(username, "brand-new-pass")).hasStatusOk();

        assertThat(get("/api/v1/audit-events?action=USER_LOCKED", admin))
                .hasStatusOk().bodyText().contains(username);
    }

    @Test
    void tscCannotLockOrDemoteItself() {
        String admin = adminToken();
        Integer adminId = json(get("/api/v1/users/me", admin), "$.id");
        assertThat(send("POST", "/api/v1/users/" + adminId + "/lock", admin, null))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("CANNOT_LOCK_SELF");
        assertThat(send("PATCH", "/api/v1/users/" + adminId + "/role", admin, "{\"role\":\"KH\"}"))
                .hasStatus(409);
    }

    @Test
    void permissionMatrixIsConfigurableButTscStaysProtected() {
        String admin = adminToken();
        String kh = register();
        String khToken = token(login(kh, "password-123"));
        Integer adminId = json(get("/api/v1/users/me", admin), "$.id");

        assertThat(get("/api/v1/users", khToken)).hasStatus(403);
        assertThat(get("/api/v1/permissions", khToken)).hasStatus(403);
        try {
            assertThat(send("PUT", "/api/v1/permissions/roles/KH", admin,
                    "{\"permissions\":[\"DASHBOARD_VIEW\",\"USER_VIEW\",\"USER_LOCK\",\"USER_ROLE_ASSIGN\"]}"))
                    .hasStatusOk();
            // Same access token, new permissions: authorities are resolved from the DB per request.
            assertThat(get("/api/v1/users", khToken)).hasStatusOk();
            // Delegated permissions never reach TSC accounts or the TSC role.
            assertThat(send("POST", "/api/v1/users/" + adminId + "/lock", khToken, null)).hasStatus(403);
            Integer khId = json(get("/api/v1/users/me", khToken), "$.id");
            String other = register();
            Integer otherId = json(get("/api/v1/users?q=" + other, admin), "$.items[0].id");
            assertThat(send("PATCH", "/api/v1/users/" + otherId + "/role", khToken, "{\"role\":\"TSC_DUYET\"}"))
                    .hasStatus(403);
            assertThat(khId).isNotNull();

            assertThat(send("PUT", "/api/v1/permissions/roles/KH", admin,
                    "{\"permissions\":[\"ROLE_PERMISSION_MANAGE\"]}"))
                    .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("PERMISSION_NOT_GRANTABLE");
            assertThat(send("PUT", "/api/v1/permissions/roles/TSC_NHAP", admin, "{\"permissions\":[]}"))
                    .hasStatus(409);
            assertThat(get("/api/v1/audit-events?action=ROLE_PERMISSIONS_UPDATED", admin))
                    .hasStatusOk().bodyText().contains("USER_LOCK");
        } finally {
            assertThat(send("PUT", "/api/v1/permissions/roles/KH", admin, "{\"permissions\":" + DEFAULT_KH + "}"))
                    .hasStatusOk();
        }
        assertThat(get("/api/v1/users", khToken)).hasStatus(403);
    }

    @Test
    void profileUpdateAndPasswordChange() {
        String username = register();
        MvcTestResult loginResult = login(username, "password-123");
        String token = token(loginResult);
        Cookie refresh = loginResult.getResponse().getCookie("rtg_refresh");

        assertThat(send("PATCH", "/api/v1/users/me", token, """
                {"fullName":"Tên Mới","email":"%s-me@example.test"}""".formatted(username)))
                .hasStatusOk().bodyJson().extractingPath("$.fullName").isEqualTo("Tên Mới");

        assertThat(send("POST", "/api/v1/users/me/password", token,
                "{\"currentPassword\":\"wrong-pass\",\"newPassword\":\"another-pass-1\"}"))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("WRONG_CURRENT_PASSWORD");
        assertThat(send("POST", "/api/v1/users/me/password", token,
                "{\"currentPassword\":\"password-123\",\"newPassword\":\"another-pass-1\"}"))
                .hasStatus(204);

        assertThat(mvc.post().uri("/api/v1/auth/refresh").cookie(refresh)).hasStatus(401);
        assertThat(login(username, "password-123")).hasStatus(401);
        assertThat(login(username, "another-pass-1")).hasStatusOk();
    }

    @Test
    void auditIsTscOnlyByDefault() {
        String kh = register();
        assertThat(get("/api/v1/audit-events", token(login(kh, "password-123")))).hasStatus(403);
        assertThat(get("/api/v1/audit-events?action=USER_REGISTERED", adminToken()))
                .hasStatusOk().bodyText().contains(kh);
    }

    // ---------------------------------------------------------------- helpers

    private String adminToken() {
        return token(login("testadmin", "test-admin-password-123"));
    }

    private String register() {
        String username = unique();
        assertThat(mvc.post().uri("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"%s","email":"%s@example.test","password":"password-123","fullName":"Khách hàng"}
                """.formatted(username, username))).hasStatus(201);
        return username;
    }

    private MvcTestResult login(String username, String password) {
        return mvc.post().uri("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)).exchange();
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

    private static String unique() {
        return "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
