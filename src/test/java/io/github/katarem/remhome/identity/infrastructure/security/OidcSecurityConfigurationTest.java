package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import io.github.katarem.remhome.support.OidcProviderMock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

/** The client registration discovered from the issuer, without starting the web application. */
class OidcSecurityConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(PropertiesConfiguration.class, OidcSecurityConfiguration.class)
            .withPropertyValues(
                    "rem-home.auth.mode=oidc",
                    "rem-home.auth.oidc.issuer-uri="
                            + OidcProviderMock.instance().issuer(OidcProviderMock.ISSUER_PATH),
                    "rem-home.auth.oidc.client-id=" + OidcProviderMock.CLIENT_ID,
                    "rem-home.auth.oidc.client-secret=" + OidcProviderMock.CLIENT_SECRET);

    @Test
    void should_register_confidential_client_with_pkce_from_discovery() {
        contextRunner.run(context -> {
            // when
            var registration =
                    context.getBean(ClientRegistrationRepository.class).findByRegistrationId("rem-home");

            // then
            assertThat(registration.getClientAuthenticationMethod())
                    .isEqualTo(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
            assertThat(registration.getClientSettings().isRequireProofKey()).isTrue();
            assertThat(registration.getScopes()).containsExactlyInAnyOrder("openid", "profile", "email", "groups");
            assertThat(registration.getRedirectUri()).isEqualTo("{baseUrl}/login/oauth2/code/{registrationId}");
            assertThat(registration.getProviderDetails().getConfigurationMetadata())
                    .containsKey("end_session_endpoint");
        });
    }

    @Test
    void should_use_public_url_for_redirect_uri_when_configured() {
        contextRunner
                .withPropertyValues("rem-home.public-url=https://home.example.com/home/")
                .run(context -> {
                    // when
                    var registration =
                            context.getBean(ClientRegistrationRepository.class).findByRegistrationId("rem-home");

                    // then
                    assertThat(registration.getRedirectUri())
                            .isEqualTo("https://home.example.com/home/login/oauth2/code/{registrationId}");
                });
    }

    @Test
    void should_use_configured_scopes() {
        contextRunner
                .withPropertyValues("rem-home.auth.oidc.scopes=openid,profile,roles")
                .run(context -> {
                    // when
                    var registration =
                            context.getBean(ClientRegistrationRepository.class).findByRegistrationId("rem-home");

                    // then
                    assertThat(registration.getScopes()).containsExactlyInAnyOrder("openid", "profile", "roles");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(RemHomeProperties.class)
    static class PropertiesConfiguration {}
}
