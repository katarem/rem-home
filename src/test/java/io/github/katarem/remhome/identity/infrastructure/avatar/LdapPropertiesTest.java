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

/** Binds the real {@code application.yml} and checks that invalid LDAP configuration fails the startup. */
class LdapPropertiesTest {

    private static final String URL = "REM_HOME_LDAP_URL=ldap://lldap:3890";
    private static final String BIND_DN = "REM_HOME_LDAP_BIND_DN=uid=rem-home,ou=people,dc=example,dc=com";
    private static final String BIND_PASSWORD = "REM_HOME_LDAP_BIND_PASSWORD=s3cret-bind-password";
    private static final String USER_BASE_DN = "REM_HOME_LDAP_USER_BASE_DN=ou=people,dc=example,dc=com";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(PropertiesConfiguration.class);

    private ApplicationContextRunner withValidDirectory() {
        return contextRunner.withSystemProperties(URL, BIND_DN, BIND_PASSWORD, USER_BASE_DN);
    }

    @Test
    void should_bind_defaults() {
        contextRunner.run(context -> {
            // then
            assertThat(context).hasNotFailed();
            var properties = context.getBean(LdapProperties.class);
            assertThat(properties.isEnabled()).isFalse();
            assertThat(properties.url()).isEmpty();
            assertThat(properties.userFilter()).isEqualTo("(&(objectClass=person)(uid={0}))");
            assertThat(properties.photoAttribute()).isEqualTo("jpegPhoto");
            assertThat(properties.timeout()).isEqualTo(Duration.ofSeconds(5));
        });
    }

    @Test
    void should_bind_complete_configuration() {
        withValidDirectory()
                .withSystemProperties(
                        "REM_HOME_LDAP_USER_FILTER=(&(objectClass=user)(sAMAccountName={0}))",
                        "REM_HOME_LDAP_PHOTO_ATTRIBUTE=thumbnailPhoto")
                .run(context -> {
                    // then
                    assertThat(context).hasNotFailed();
                    var properties = context.getBean(LdapProperties.class);
                    assertThat(properties.isEnabled()).isTrue();
                    assertThat(properties.url()).isEqualTo("ldap://lldap:3890");
                    assertThat(properties.bindDn()).isEqualTo("uid=rem-home,ou=people,dc=example,dc=com");
                    assertThat(properties.bindPassword()).isEqualTo("s3cret-bind-password");
                    assertThat(properties.userBaseDn()).isEqualTo("ou=people,dc=example,dc=com");
                    assertThat(properties.userFilter()).isEqualTo("(&(objectClass=user)(sAMAccountName={0}))");
                    assertThat(properties.photoAttribute()).isEqualTo("thumbnailPhoto");
                });
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"ldaps://ldap.example.com:636", "ldap://192.168.1.20", "ldaps://[fd00::1]:636", "ldap://lldap/"})
    void should_accept_ldap_and_ldaps_urls(String url) {
        withValidDirectory().withSystemProperties("REM_HOME_LDAP_URL=" + url).run(context -> {
            // then
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(LdapProperties.class).url()).isEqualTo(url);
        });
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "http://x",
                "ldap://host/dc=example,dc=com",
                "lldap:3890",
                "ldap://host:3890?uid",
                "ldap://user@host",
                "ldap://a ldap://b"
            })
    void should_fail_startup_naming_the_variable_when_url_is_invalid(String url) {
        assertStartupFailsNaming(
                withValidDirectory().withSystemProperties("REM_HOME_LDAP_URL=" + url), "REM_HOME_LDAP_URL");
    }

    @ParameterizedTest
    @ValueSource(strings = {BIND_DN, BIND_PASSWORD, USER_BASE_DN})
    void should_fail_startup_naming_the_url_when_directory_is_configured_without_it(String setting) {
        assertStartupFailsNaming(contextRunner.withSystemProperties(setting), "REM_HOME_LDAP_URL");
    }

    @ParameterizedTest
    @ValueSource(strings = {"REM_HOME_LDAP_BIND_DN=", "REM_HOME_LDAP_BIND_DN=rem-home"})
    void should_fail_startup_naming_the_variable_when_bind_dn_is_missing_or_invalid(String setting) {
        assertStartupFailsNaming(withValidDirectory().withSystemProperties(setting), "REM_HOME_LDAP_BIND_DN");
    }

    @Test
    void should_fail_startup_naming_the_variable_when_bind_password_is_missing() {
        assertStartupFailsNaming(
                withValidDirectory().withSystemProperties("REM_HOME_LDAP_BIND_PASSWORD="),
                "REM_HOME_LDAP_BIND_PASSWORD");
    }

    @ParameterizedTest
    @ValueSource(strings = {"REM_HOME_LDAP_USER_BASE_DN=", "REM_HOME_LDAP_USER_BASE_DN=people"})
    void should_fail_startup_naming_the_variable_when_user_base_dn_is_missing_or_invalid(String setting) {
        assertStartupFailsNaming(withValidDirectory().withSystemProperties(setting), "REM_HOME_LDAP_USER_BASE_DN");
    }

    @ParameterizedTest
    @ValueSource(strings = {"(uid=alice)", "(&(uid={0})(mail={1}))", "uid={0}", "(uid={0}"})
    void should_fail_startup_naming_the_variable_when_user_filter_is_invalid(String filter) {
        assertStartupFailsNaming(
                withValidDirectory().withSystemProperties("REM_HOME_LDAP_USER_FILTER=" + filter),
                "REM_HOME_LDAP_USER_FILTER");
    }

    @ParameterizedTest
    @ValueSource(strings = {"jpeg photo", "1photo", "jpeg_photo"})
    void should_fail_startup_naming_the_variable_when_photo_attribute_is_invalid(String attribute) {
        assertStartupFailsNaming(
                withValidDirectory().withSystemProperties("REM_HOME_LDAP_PHOTO_ATTRIBUTE=" + attribute),
                "REM_HOME_LDAP_PHOTO_ATTRIBUTE");
    }

    @Test
    void should_not_print_bind_password() {
        withValidDirectory().run(context -> {
            // then
            var properties = context.getBean(LdapProperties.class);
            assertThat(properties.toString()).contains("ldap://lldap:3890").doesNotContain("s3cret-bind-password");
        });
    }

    private static void assertStartupFailsNaming(ApplicationContextRunner runner, String variable) {
        runner.run(context -> {
            // then
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining(variable);
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(LdapProperties.class)
    static class PropertiesConfiguration {}
}
