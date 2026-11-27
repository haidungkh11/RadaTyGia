package vn.radartygia;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Smoke test: full context against a real PostgreSQL (Testcontainers), Flyway applied, health is UP. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RadarTyGiaApplicationTests {

	@Autowired
	MockMvcTester mvc;

	@Test
	void healthIsUpAndHidesDetails() {
		assertThat(mvc.get().uri("/actuator/health"))
				.hasStatusOk()
				.bodyJson().extractingPath("$.status").isEqualTo("UP");
		assertThat(mvc.get().uri("/actuator/health"))
				.bodyText().doesNotContain("db").doesNotContain("diskSpace");
	}

	@Test
	void protectedPathWithoutTokenReturnsProblemDetailWithCorrelationId() {
		assertThat(mvc.get().uri("/api/v1/does-not-exist").header("X-Request-Id", "test-request-0001"))
				.hasStatus(401)
				.hasHeader("X-Request-Id", "test-request-0001")
				.bodyJson()
				.extractingPath("$.correlationId").isEqualTo("test-request-0001");
	}

	@Test
	void openApiDocsAreServed() {
		assertThat(mvc.get().uri("/v3/api-docs"))
				.hasStatusOk()
				.bodyText().contains("/api/v1/info").contains("/api/v1/auth/login");
	}

}
