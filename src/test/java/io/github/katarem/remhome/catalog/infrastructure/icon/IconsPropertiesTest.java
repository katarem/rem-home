package io.github.katarem.remhome.catalog.infrastructure.icon;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

/** Binds the real {@code application.yml} and checks that invalid icon configuration fails the startup. */
class IconsPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void should_bind_documented_defaults() {
        contextRunner.run(context -> {
            // then
            assertThat(context).hasNotFailed();
            var properties = context.getBean(IconsProperties.class);
            assertThat(properties.dashboardIconsBaseUrl())
                    .isEqualTo("https://cdn.jsdelivr.net/gh/homarr-labs/dashboard-icons");
            assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(5));
            assertThat(properties.maxBytes()).isEqualTo(DataSize.ofMegabytes(1));
        });
    }

    @Test
    void should_remove_trailing_slash_from_dashboard_icons_base_url() {
        contextRunner
                .withPropertyValues("rem-home.icons.dashboard-icons-base-url=https://icons.example.com/mirror/")
                .run(context -> {
                    // then
                    assertThat(context.getBean(IconsProperties.class).dashboardIconsBaseUrl())
                            .isEqualTo("https://icons.example.com/mirror");
                });
    }

    @Test
    void should_fail_startup_when_dashboard_icons_base_url_is_not_http() {
        contextRunner
                .withPropertyValues("rem-home.icons.dashboard-icons-base-url=file:/srv/icons")
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining("rem-home.icons.dashboard-icons-base-url");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(IconsProperties.class)
    static class PropertiesConfiguration {}
}
