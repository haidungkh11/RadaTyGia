package vn.radartygia.costprice;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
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
class CostPriceTests {

    /** Each test uses its own dates so tests sharing the database never collide on (currency, date). */
    private static final AtomicInteger DAY = new AtomicInteger();

    @Autowired
    MockMvcTester mvc;

    @Test
    void createListUpdateAndDeleteWithAuditFields() {
        String admin = adminToken();
        String date = nextDate();
        MvcTestResult created = send("POST", "/api/v1/cost-prices", admin, body("usd", date, "25350.123456", "25700.5", null));
        assertThat(created).hasStatus(201);
        assertThat(created).bodyJson().extractingPath("$.baseCurrency").isEqualTo("USD");
        assertThat(created).bodyJson().extractingPath("$.quoteCurrency").isEqualTo("VND");
        // Decimal strings, full precision, no float artifacts.
        assertThat(created).bodyJson().extractingPath("$.bankBuyPrice").isEqualTo("25350.123456");
        assertThat(created).bodyJson().extractingPath("$.bankSellPrice").isEqualTo("25700.500000");
        assertThat(created).bodyJson().extractingPath("$.createdBy").isEqualTo("testadmin");
        assertThat(created).bodyJson().extractingPath("$.modifiedBy").isEqualTo("testadmin");
        Integer id = json(created, "$.id");
        Integer version = json(created, "$.version");

        assertThat(get("/api/v1/cost-prices?baseCurrency=USD&from=" + date + "&to=" + date, admin))
                .hasStatusOk().bodyJson().extractingPath("$.totalItems").isEqualTo(1);

        MvcTestResult updated = send("PUT", "/api/v1/cost-prices/" + id, admin, body("USD", date, "25360", "25710", version));
        assertThat(updated).hasStatusOk().bodyJson().extractingPath("$.bankBuyPrice").isEqualTo("25360.000000");
        assertThat((Integer) json(updated, "$.version")).isGreaterThan(version);

        // Stale version (another user updated first) is rejected, not silently overwritten.
        assertThat(send("PUT", "/api/v1/cost-prices/" + id, admin, body("USD", date, "1", "2", version)))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("COST_PRICE_STALE");

        assertThat(send("DELETE", "/api/v1/cost-prices/" + id, admin, null)).hasStatus(204);
        assertThat(get("/api/v1/cost-prices/" + id, admin)).hasStatus(404);
        assertThat(get("/api/v1/audit-events?action=COST_PRICE_DELETED", admin))
                .hasStatusOk().bodyText().contains("USD/VND " + date);
    }

    @Test
    void onePerCurrencyPerDate() {
        String admin = adminToken();
        String date = nextDate();
        assertThat(send("POST", "/api/v1/cost-prices", admin, body("EUR", date, "27000", "27500", null))).hasStatus(201);
        assertThat(send("POST", "/api/v1/cost-prices", admin, body("EUR", date, "27100", "27600", null)))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("COST_PRICE_DUPLICATE");
        // Same date, different currency is fine.
        assertThat(send("POST", "/api/v1/cost-prices", admin, body("JPY", date, "165.25", "170.1", null))).hasStatus(201);
    }

    @Test
    void validatesCurrencyAndPrices() {
        String admin = adminToken();
        String date = nextDate();
        assertThat(send("POST", "/api/v1/cost-prices", admin, body("XYZ", date, "1", "2", null)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CURRENCY");
        assertThat(send("POST", "/api/v1/cost-prices", admin, body("VND", date, "1", "2", null)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CURRENCY");
        assertThat(send("POST", "/api/v1/cost-prices", admin, body("USD", date, "0", "2", null)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("INVALID_PRICE");
        assertThat(send("POST", "/api/v1/cost-prices", admin, body("USD", date, "25700", "25350", null)))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("SELL_BELOW_BUY");
        // Too many decimals, negative, exponent and float-looking input are rejected (never rounded).
        for (String bad : new String[] {"1.1234567", "-1", "1e5", "1,5", ""}) {
            assertThat(send("POST", "/api/v1/cost-prices", admin, body("USD", date, bad, "99", null)))
                    .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        }
        assertThat(get("/api/v1/cost-prices?from=2030-01-02&to=2030-01-01", admin)).hasStatus(400);
    }

    @Test
    void bulkDeleteRemovesSelectedRecords() {
        String admin = adminToken();
        String d1 = nextDate();
        String d2 = nextDate();
        Integer a = json(send("POST", "/api/v1/cost-prices", admin, body("GBP", d1, "31000", "32000", null)), "$.id");
        Integer b = json(send("POST", "/api/v1/cost-prices", admin, body("GBP", d2, "31100", "32100", null)), "$.id");
        assertThat(send("POST", "/api/v1/cost-prices/bulk-delete", admin, "{\"ids\":[" + a + "," + b + ",999999]}"))
                .hasStatusOk().bodyJson().extractingPath("$.deleted").isEqualTo(2);
        assertThat(send("POST", "/api/v1/cost-prices/bulk-delete", admin, "{\"ids\":[]}")).hasStatus(400);
    }

    @Test
    void permissionsKhNoneCnViewOnlyTscManage() throws Exception {
        String admin = adminToken();
        String kh = register();
        String khToken = token(login(kh, "password-123"));
        assertThat(get("/api/v1/cost-prices", khToken)).hasStatus(403);

        Integer id = json(get("/api/v1/users?q=" + kh, admin), "$.items[0].id");
        // CN became RM (ADR-0008): RM needs a branch.
        String branchCode = "B" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        Integer branchId = com.jayway.jsonpath.JsonPath.read(send("POST", "/api/v1/branches", admin,
                "{\"code\":\"" + branchCode + "\",\"name\":\"CN test\",\"status\":\"ACTIVE\"}")
                .getResponse().getContentAsString(), "$.id");
        assertThat(send("PATCH", "/api/v1/users/" + id + "/role", admin,
                "{\"role\":\"RM\",\"branchId\":" + branchId + "}")).hasStatusOk();
        String cnToken = token(login(kh, "password-123"));
        assertThat(get("/api/v1/cost-prices", cnToken)).hasStatusOk();
        assertThat(send("POST", "/api/v1/cost-prices", cnToken, body("USD", nextDate(), "1", "2", null))).hasStatus(403);
        assertThat(send("POST", "/api/v1/cost-prices/bulk-delete", cnToken, "{\"ids\":[1]}")).hasStatus(403);
    }

    // ---------------------------------------------------------------- helpers

    private static String nextDate() {
        return LocalDate.of(2020, 1, 1).plusDays(DAY.incrementAndGet()).toString();
    }

    private static String body(String currency, String date, String buy, String sell, Integer version) {
        return """
                {"baseCurrency":"%s","dataDate":"%s","bankBuyPrice":"%s","bankSellPrice":"%s"%s}"""
                .formatted(currency, date, buy, sell, version == null ? "" : ",\"version\":" + version);
    }

    private String adminToken() {
        return token(login("testadmin", "test-admin-password-123"));
    }

    private String register() {
        String username = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        assertThat(mvc.post().uri("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"%s","email":"%s@example.test","password":"password-123","fullName":"Khách"}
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
}
