package vn.radartygia.identity.bootstrap;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import vn.radartygia.user.entity.Role;
import vn.radartygia.user.service.UserService;

class AdminBootstrapTest {

    private final UserService userService = mock(UserService.class);

    private AdminBootstrap bootstrap(String password, boolean allowWeak) {
        when(userService.existsByUsername("admin")).thenReturn(false);
        return new AdminBootstrap(
                new AdminBootstrapProperties("admin", password, "admin@example.test", null, allowWeak), userService);
    }

    @Test
    void rejectsShortPasswordByDefault() {
        assertThatThrownBy(() -> bootstrap("1", false).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 12");
        verify(userService, never()).createWithRole(any(), any(), any(), any(), any());
    }

    @Test
    void allowsShortPasswordOnlyWhenExplicitlyEnabled() {
        bootstrap("1", true).run(null);
        verify(userService).createWithRole("admin", "admin@example.test", "1", "Quản trị hệ thống", Role.TSC_NHAP);
    }

    @Test
    void neverOverwritesExistingAccount() {
        when(userService.existsByUsername("admin")).thenReturn(true);
        new AdminBootstrap(new AdminBootstrapProperties("admin", "1", null, null, true), userService).run(null);
        verify(userService, never()).createWithRole(any(), any(), any(), any(), any());
    }
}
