package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.logout.SimpleUrlLogoutSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;

/**
 * OpenID Connect mode: rem-home is a confidential client (authorization code with PKCE) and keeps the login in the
 * HTTP session.
 */
final class OidcAuthenticationMode implements AuthenticationModeConfigurer {

    static final String REGISTRATION_ID = "rem-home";
    static final String AUTHORIZATION_PATH = "/oauth2/authorization/" + REGISTRATION_ID;

    private final RemHomeProperties properties;
    private final ClientRegistrationRepository clientRegistrations;
    private final RemHomeOidcUserService userService;

    OidcAuthenticationMode(
            RemHomeProperties properties,
            ClientRegistrationRepository clientRegistrations,
            RemHomeOidcUserService userService) {
        this.properties = properties;
        this.clientRegistrations = clientRegistrations;
        this.userService = userService;
    }

    @Override
    public void configure(HttpSecurity http) {
        http.oauth2Login(login -> login.clientRegistrationRepository(clientRegistrations)
                        .userInfoEndpoint(userInfo -> userInfo.oidcUserService(userService)))
                .requestCache(requestCache -> requestCache.requestCache(browserNavigationRequestCache()));
    }

    @Override
    public AuthenticationEntryPoint browserEntryPoint() {
        return new LoginUrlAuthenticationEntryPoint(AUTHORIZATION_PATH);
    }

    /**
     * Uses the provider's {@code end_session_endpoint} (RP-initiated logout with {@code id_token_hint}) when it is
     * announced; otherwise {@code rem-home.logout-url}, or the rem-home home page as a last resort.
     */
    @Override
    public SimpleUrlLogoutSuccessHandler logoutSuccessHandler() {
        var handler = new OidcClientInitiatedLogoutSuccessHandler(clientRegistrations);
        handler.setPostLogoutRedirectUri(homeUrl("{baseUrl}/"));
        handler.setDefaultTargetUrl(properties.logoutUrl().isEmpty() ? homeUrl("/") : properties.logoutUrl());
        handler.setAlwaysUseDefaultTargetUrl(true);
        return handler;
    }

    /** After login, only return to pages the user navigated to; never to an API response. */
    private static RequestCache browserNavigationRequestCache() {
        var requestCache = new HttpSessionRequestCache();
        requestCache.setRequestMatcher(new AndRequestMatcher(
                PathPatternRequestMatcher.pathPattern(HttpMethod.GET, "/**"),
                new NegatedRequestMatcher(SecurityConfiguration.API_REQUESTS)));
        return requestCache;
    }

    private String homeUrl(String fallback) {
        return properties.publicUrl().isEmpty() ? fallback : properties.publicUrl() + "/";
    }
}
