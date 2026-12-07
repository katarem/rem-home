package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ClientRegistrations;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

/**
 * Active when {@code rem-home.auth.mode=oidc}. The provider is configured by OpenID Connect discovery from the issuer
 * at startup, so rem-home does not start while the provider is unreachable.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "rem-home.auth.mode", havingValue = "oidc")
class OidcSecurityConfiguration {

    private static final String CALLBACK_PATH = "/login/oauth2/code/{registrationId}";

    @Bean
    ClientRegistrationRepository clientRegistrationRepository(RemHomeProperties properties) {
        var oidc = properties.auth().oidc();
        var redirectUri = (properties.publicUrl().isEmpty() ? "{baseUrl}" : properties.publicUrl()) + CALLBACK_PATH;
        var registration = ClientRegistrations.fromIssuerLocation(oidc.issuerUri())
                .registrationId(OidcAuthenticationMode.REGISTRATION_ID)
                .clientId(oidc.clientId())
                .clientSecret(oidc.clientSecret())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .scope(oidc.scopes())
                .redirectUri(redirectUri)
                .clientSettings(ClientRegistration.ClientSettings.builder()
                        .requireProofKey(true)
                        .build())
                .build();
        return new InMemoryClientRegistrationRepository(registration);
    }

    @Bean
    RemHomeOidcUserService remHomeOidcUserService(RemHomeProperties properties, ApplicationEventPublisher events) {
        var oidc = properties.auth().oidc();
        return new RemHomeOidcUserService(
                new OidcIdentityMapper(oidc.usernameClaim(), oidc.groupsClaim()), properties.adminGroupName(), events);
    }

    @Bean
    AuthenticationModeConfigurer oidcAuthenticationMode(
            RemHomeProperties properties,
            ClientRegistrationRepository clientRegistrationRepository,
            RemHomeOidcUserService remHomeOidcUserService) {
        return new OidcAuthenticationMode(properties, clientRegistrationRepository, remHomeOidcUserService);
    }
}
