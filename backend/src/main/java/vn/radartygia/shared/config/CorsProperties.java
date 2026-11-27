package vn.radartygia.shared.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Exact list of browser origins allowed to call {@code /api/**}. Wildcards are rejected at startup.
 * Empty by default: same-origin deployments (frontend served behind the same reverse proxy) need no CORS.
 */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        for (String origin : allowedOrigins) {
            if (origin.isBlank() || origin.contains("*")) {
                throw new IllegalArgumentException("app.cors.allowed-origins must list exact origins, got: " + origin);
            }
        }
    }
}
