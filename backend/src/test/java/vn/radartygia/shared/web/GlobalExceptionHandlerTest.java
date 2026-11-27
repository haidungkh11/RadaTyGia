package vn.radartygia.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    @RestController
    static class FailingController {
        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("SELECT secret FROM provider_credentials @ db.internal");
        }
    }

    private final MockMvcTester mvc = MockMvcTester.create(MockMvcBuilders
            .standaloneSetup(new FailingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .addFilters(new CorrelationIdFilter())
            .build());

    @Test
    void unexpectedErrorReturnsGenericProblemWithoutInternalDetails() {
        var result = mvc.get().uri("/boom").header(CorrelationIdFilter.HEADER, "abc-12345").exchange();

        assertThat(result).hasStatus(500);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo(ErrorCodes.INTERNAL_ERROR);
        assertThat(result).bodyJson().extractingPath("$.correlationId").isEqualTo("abc-12345");
        assertThat(result).bodyText()
                .doesNotContain("SELECT")
                .doesNotContain("db.internal")
                .doesNotContain("IllegalStateException");
    }

    @Test
    void unsafeOrMissingCorrelationIdIsReplaced() {
        assertThat(CorrelationIdFilter.resolve(null)).hasSize(36);
        assertThat(CorrelationIdFilter.resolve("bad id\r\ninjected")).doesNotContain("injected");
        assertThat(CorrelationIdFilter.resolve("short")).isNotEqualTo("short");
        assertThat(CorrelationIdFilter.resolve("valid-id-123")).isEqualTo("valid-id-123");
    }
}
