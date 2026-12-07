package io.github.katarem.remhome.identity.infrastructure.avatar;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/** Binds the real {@code application.yml} and checks that invalid avatar configuration fails the startup. */
class AvatarPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void should_bind_defaults() {
        contextRunner.run(context -> {
            // then
            assertThat(context).hasNotFailed();
            var properties = context.getBean(AvatarProperties.class);
            assertThat(properties.allowedHosts()).isEmpty();
            assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(5));
            assertThat(properties.maxAge()).isEqualTo(Duration.ofHours(24));
        });
    }

    @Test
    void should_normalize_allowed_hosts() {
        contextRunner
                .withSystemProperties("REM_HOME_AVATAR_ALLOWED_HOSTS= NextCloud.LAN ,[FD00::20],,192.168.1.20")
                .run(context -> {
                    // then
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(AvatarProperties.class).allowedHosts())
                            .containsExactly("nextcloud.lan", "fd00::20", "192.168.1.20");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://x", "host:8080", "*.lan", "a/b", "nas_1.lan", "-nas.lan"})
    void should_fail_startup_naming_the_variable_when_allowed_host_is_invalid(String entry) {
        contextRunner
                .withSystemProperties("REM_HOME_AVATAR_ALLOWED_HOSTS=nas.lan," + entry)
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("REM_HOME_AVATAR_ALLOWED_HOSTS");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AvatarProperties.class)
    static class PropertiesConfiguration {}
}
