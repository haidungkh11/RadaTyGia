package vn.radartygia;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Exposes the package-private {@link TestcontainersConfiguration} to tests in sub-packages. */
public final class TestcontainersConfigurationAccess {

    private TestcontainersConfigurationAccess() {
    }

    @Configuration(proxyBeanMethods = false)
    @Import(TestcontainersConfiguration.class)
    public static class Config {
    }
}
