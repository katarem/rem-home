package io.github.katarem.remhome.identity.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties.AuthMode;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

/** Binds the real {@code application.yml} and checks that invalid configuration fails the startup (fail fast). */
class RemHomePropertiesTest {

    private static final String HEADER_MODE = "rem-home.auth.mode=header";
    private static final String LOGOUT_URL = "rem-home.logout-url=https://auth.example.com/logout";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void should_fail_startup_when_auth_mode_is_missing() {
        contextRunner.withPropertyValues("rem-home.auth.mode=").run(context -> {
            // then
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("rem-home.auth.mode");
        });
    }

    @Test
    void should_fail_startup_when_auth_mode_is_unknown() {
        contextRunner.withPropertyValues("rem-home.auth.mode=ldap").run(context -> {
            // then
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("rem-home.auth.mode");
        });
    }

    @Test
    void should_fail_startup_when_header_mode_has_no_logout_url() {
        contextRunner.withPropertyValues(HEADER_MODE).run(context -> {
            // then
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("rem-home.logout-url");
        });
    }

    @Test
    void should_fail_startup_when_header_mode_has_no_trusted_proxies() {
        contextRunner
                .withPropertyValues(HEADER_MODE, LOGOUT_URL, "rem-home.trusted-proxies=")
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("rem-home.trusted-proxies");
                });
    }

    @Test
    void should_fail_startup_when_a_trusted_proxy_is_not_a_cidr_range() {
        contextRunner
                .withPropertyValues(HEADER_MODE, LOGOUT_URL, "rem-home.trusted-proxies=10.0.0.0/8,proxy.example.com")
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("rem-home.trusted-proxies");
                });
    }

    @Test
    void should_fail_startup_when_oidc_mode_has_no_issuer() {
        contextRunner
                .withPropertyValues(
                        "rem-home.auth.mode=oidc",
                        "rem-home.auth.oidc.client-id=rem-home",
                        "rem-home.auth.oidc.client-secret=secret")
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("rem-home.auth.oidc.issuer-uri");
                });
    }

    @Test
    void should_fail_startup_when_oidc_scopes_do_not_include_openid() {
        contextRunner
                .withPropertyValues(
                        "rem-home.auth.mode=oidc",
                        "rem-home.auth.oidc.issuer-uri=https://auth.example.com",
                        "rem-home.auth.oidc.client-id=rem-home",
                        "rem-home.auth.oidc.client-secret=secret",
                        "rem-home.auth.oidc.scopes=profile,email")
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("rem-home.auth.oidc.scopes");
                });
    }

    @Test
    void should_fail_startup_when_a_url_is_not_http() {
        contextRunner
                .withPropertyValues(HEADER_MODE, "rem-home.logout-url=javascript:alert(1)")
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("rem-home.logout-url");
                });
    }

    @Test
    void should_fail_startup_when_admin_group_is_not_a_valid_group_name() {
        contextRunner
                .withPropertyValues(HEADER_MODE, LOGOUT_URL, "rem-home.admin-group=home admins")
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining("rem-home.admin-group");
                });
    }

    @Test
    void should_bind_documented_defaults_when_header_mode_is_complete() {
        contextRunner.withPropertyValues(HEADER_MODE, LOGOUT_URL).run(context -> {
            // then
            assertThat(context).hasNotFailed();
            var properties = context.getBean(RemHomeProperties.class);
            assertThat(properties.auth().mode()).isEqualTo(AuthMode.HEADER);
            assertThat(properties.adminGroup()).isEqualTo("rem_home_admin");
            assertThat(properties.accountUrl()).isEmpty();
            assertThat(properties.publicUrl()).isEmpty();
            assertThat(properties.trustedProxies()).containsExactly("127.0.0.1/32", "::1/128");
            var header = properties.auth().header();
            assertThat(header.user()).isEqualTo("Remote-User");
            assertThat(header.groups()).isEqualTo("Remote-Groups");
            assertThat(header.name()).isEqualTo("Remote-Name");
            assertThat(header.email()).isEqualTo("Remote-Email");
            assertThat(header.groupsSeparator()).isEqualTo(",");
            var oidc = properties.auth().oidc();
            assertThat(oidc.scopes()).containsExactly("openid", "profile", "email", "groups");
            assertThat(oidc.groupsClaim()).isEqualTo("groups");
            assertThat(oidc.usernameClaim()).isEqualTo("preferred_username");
            assertThat(properties.icons().timeout()).isEqualTo(Duration.ofSeconds(5));
            assertThat(properties.icons().maxBytes()).isEqualTo(DataSize.ofMegabytes(1));
        });
    }

    @Test
    void should_bind_oidc_mode_and_normalize_public_url_when_configuration_is_complete() {
        contextRunner
                .withPropertyValues(
                        "rem-home.auth.mode=OIDC",
                        "rem-home.auth.oidc.issuer-uri=https://auth.example.com",
                        "rem-home.auth.oidc.client-id=rem-home",
                        "rem-home.auth.oidc.client-secret=secret",
                        "rem-home.auth.oidc.groups-claim=roles",
                        "rem-home.public-url=https://home.example.com/home/")
                .run(context -> {
                    // then
                    assertThat(context).hasNotFailed();
                    var properties = context.getBean(RemHomeProperties.class);
                    assertThat(properties.auth().mode()).isEqualTo(AuthMode.OIDC);
                    assertThat(properties.auth().oidc().groupsClaim()).isEqualTo("roles");
                    assertThat(properties.publicUrl()).isEqualTo("https://home.example.com/home");
                    assertThat(properties.auth().oidc().toString()).doesNotContain("secret");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(RemHomeProperties.class)
    static class PropertiesConfiguration {}
}
