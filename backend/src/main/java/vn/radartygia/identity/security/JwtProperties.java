package vn.radartygia.identity.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings. {@code secret} comes from the environment ({@code APP_JWT_SECRET}) and must be at least 32 bytes;
 * the application refuses to start otherwise.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        String refreshCookieName,
        boolean refreshCookieSecure) {

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret (APP_JWT_SECRET) must be set and at least 32 bytes long");
        }
        issuer = issuer == null || issuer.isBlank() ? "radar-ty-gia" : issuer;
        accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(15) : accessTokenTtl;
        refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(7) : refreshTokenTtl;
        refreshCookieName = refreshCookieName == null || refreshCookieName.isBlank()
                ? "rtg_refresh" : refreshCookieName;
    }

    @Override
    public String toString() {
        return "JwtProperties[issuer=" + issuer + ", secret=***]";
    }
}
