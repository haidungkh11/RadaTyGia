package vn.radartygia.identity.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import vn.radartygia.user.entity.Role;
import vn.radartygia.user.service.UserService;

/**
 * Creates the initial TSC admin on startup when {@code ADMIN_USERNAME}/{@code ADMIN_PASSWORD} are configured and
 * the account does not exist yet. Never overwrites an existing account. No credentials are hardcoded.
 */
@Component
@EnableConfigurationProperties(AdminBootstrapProperties.class)
public class AdminBootstrap implements ApplicationRunner {

    static final int MIN_PASSWORD_LENGTH = 12;
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AdminBootstrapProperties properties;
    private final UserService userService;

    public AdminBootstrap(AdminBootstrapProperties properties, UserService userService) {
        this.properties = properties;
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isConfigured()) {
            log.info("Admin bootstrap skipped: ADMIN_USERNAME/ADMIN_PASSWORD not configured");
            return;
        }
        if (userService.existsByUsername(properties.username())) {
            log.info("Admin bootstrap skipped: account already exists");
            return;
        }
        if (properties.password().length() > 72) {
            throw new IllegalStateException("ADMIN_PASSWORD must be at most 72 characters");
        }
        if (properties.password().length() < MIN_PASSWORD_LENGTH) {
            if (!properties.allowWeakPassword()) {
                throw new IllegalStateException("ADMIN_PASSWORD must be at least 12 characters");
            }
            log.warn("Admin bootstrap: weak admin password allowed (local development only)");
        }
        String email = properties.email() == null || properties.email().isBlank()
                ? properties.username() + "@localhost.invalid" : properties.email();
        String fullName = properties.fullName() == null || properties.fullName().isBlank()
                ? "Quản trị hệ thống" : properties.fullName();
        userService.createWithRole(properties.username(), email, properties.password(), fullName, Role.TSC_NHAP);
        log.info("Admin bootstrap: initial head-office (TSC_NHAP) account created");
    }
}
