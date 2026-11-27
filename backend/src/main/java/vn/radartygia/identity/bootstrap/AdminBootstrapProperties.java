package vn.radartygia.identity.bootstrap;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Initial TSC admin, supplied only via environment/secret configuration (ADMIN_* variables).
 *
 * @param allowWeakPassword local development only: skips the 12-character minimum. Must never be enabled
 *                          outside the git-ignored {@code application-local.yml}.
 */
@ConfigurationProperties(prefix = "app.bootstrap.admin")
public record AdminBootstrapProperties(
        String username, String password, String email, String fullName, boolean allowWeakPassword) {

    public boolean isConfigured() {
        return username != null && !username.isBlank() && password != null && !password.isBlank();
    }

    @Override
    public String toString() {
        return "AdminBootstrapProperties[username=" + username + ", password=***]";
    }
}
