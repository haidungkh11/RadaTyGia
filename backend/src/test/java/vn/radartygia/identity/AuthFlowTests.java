package vn.radartygia.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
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
class AuthFlowTests {

    private static final String ADMIN = "testadmin";
    private static final String ADMIN_PASSWORD = "test-admin-password-123";

    @Autowired
    MockMvcTester mvc;

    @Test
    void infoIsPublicAndReturnsProjectName() {
        assertThat(mvc.get().uri("/api/v1/info"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.name").isEqualTo("Radar Tỷ Giá");
    }

    @Test
    void registerAlwaysCreatesKhEvenIfRoleIsSupplied() {
        String username = uniqueName();
        MvcTestResult result = post("/api/v1/auth/register", """
                {"username":"%s","email":"%s@example.test","password":"password-123","fullName":"Khách A","role":"TSC"}
                """.formatted(username, username));
        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().extractingPath("$.role").isEqualTo("KH");
        assertThat(result).bodyText().doesNotContain("password");

        assertThat(post("/api/v1/auth/register", """
                {"username":"%s","email":"other-%s@example.test","password":"password-123","fullName":"B"}
                """.formatted(username.toUpperCase(), username)))
                .hasStatus(409)
                .bodyJson().extractingPath("$.code").isEqualTo("USERNAME_TAKEN");
    }

    @Test
    void registerValidatesInput() {
        assertThat(post("/api/v1/auth/register", """
                {"username":"a","email":"not-an-email","password":"short","fullName":""}
                """))
                .hasStatus(400)
                .bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void loginFailureIsGeneric() {
        MvcTestResult wrongPassword = login(ADMIN, "wrong-password");
        MvcTestResult unknownUser = login("nobody-" + uniqueName(), "wrong-password");
        assertThat(wrongPassword).hasStatus(401).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CREDENTIALS");
        assertThat(unknownUser).hasStatus(401).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void khCanReadOwnProfileButNotUserList() {
        String username = registerKh();
        String token = accessToken(login(username, "password-123"));

        assertThat(mvc.get().uri("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .hasStatusOk()
                .bodyJson().extractingPath("$.username").isEqualTo(username);
        assertThat(mvc.get().uri("/api/v1/users").header("Authorization", "Bearer " + token))
                .hasStatus(403);
        assertThat(mvc.get().uri("/api/v1/users/me")).hasStatus(401);
        assertThat(mvc.get().uri("/api/v1/users/me").header("Authorization", "Bearer forged.token.value"))
                .hasStatus(401);
    }

    @Test
    void bootstrappedAdminIsTscAndCanManageRoles() {
        MvcTestResult adminLogin = login(ADMIN, ADMIN_PASSWORD);
        assertThat(adminLogin).hasStatusOk().bodyJson().extractingPath("$.user.role").isEqualTo("TSC_NHAP");
        String adminToken = accessToken(adminLogin);

        assertThat(mvc.get().uri("/api/v1/users").header("Authorization", "Bearer " + adminToken)).hasStatusOk();

        String username = registerKh();
        Integer userId = json(login(username, "password-123"), "$.user.id");
        assertThat(mvc.patch().uri("/api/v1/users/{id}/role", userId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"TSC_DUYET\"}"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.role").isEqualTo("TSC_DUYET");

        Integer adminId = json(adminLogin, "$.user.id");
        assertThat(mvc.patch().uri("/api/v1/users/{id}/role", adminId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"KH\"}"))
                .hasStatus(409);
    }

    @Test
    void refreshRotatesTokenAndDetectsReuse() {
        String username = registerKh();
        MvcTestResult loginResult = login(username, "password-123");
        Cookie first = loginResult.getResponse().getCookie("rtg_refresh");
        assertThat(first).isNotNull();
        assertThat(first.isHttpOnly()).isTrue();
        assertThat(loginResult).bodyText().doesNotContain(first.getValue());

        MvcTestResult refreshed = mvc.post().uri("/api/v1/auth/refresh").cookie(first).exchange();
        assertThat(refreshed).hasStatusOk();
        Cookie second = refreshed.getResponse().getCookie("rtg_refresh");
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        // Reusing the rotated token fails and revokes the whole family, including the newest token.
        assertThat(mvc.post().uri("/api/v1/auth/refresh").cookie(first)).hasStatus(401);
        assertThat(mvc.post().uri("/api/v1/auth/refresh").cookie(second)).hasStatus(401);
    }

    @Test
    void logoutRevokesRefreshToken() {
        String username = registerKh();
        Cookie cookie = login(username, "password-123").getResponse().getCookie("rtg_refresh");
        assertThat(mvc.post().uri("/api/v1/auth/logout").cookie(cookie)).hasStatus(204);
        assertThat(mvc.post().uri("/api/v1/auth/refresh").cookie(cookie)).hasStatus(401);
    }

    private String registerKh() {
        String username = uniqueName();
        assertThat(post("/api/v1/auth/register", """
                {"username":"%s","email":"%s@example.test","password":"password-123","fullName":"Khách hàng"}
                """.formatted(username, username))).hasStatus(201);
        return username;
    }

    private MvcTestResult login(String username, String password) {
        return post("/api/v1/auth/login", """
                {"username":"%s","password":"%s"}""".formatted(username, password));
    }

    private MvcTestResult post(String uri, String json) {
        return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private static String accessToken(MvcTestResult result) {
        return json(result, "$.accessToken");
    }

    private static <T> T json(MvcTestResult result, String path) {
        try {
            return JsonPath.read(result.getResponse().getContentAsString(), path);
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String uniqueName() {
        return "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
