package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.SimpleUrlLogoutSuccessHandler;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationProvider;
import org.springframework.security.web.authentication.preauth.RequestHeaderAuthenticationFilter;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.savedrequest.NullRequestCache;

/**
 * Forward-auth mode: the reverse proxy authenticates the user and sends the identity in headers, which
 * {@link TrustedProxyFilter} has already removed unless the request comes from a trusted proxy. Every request carries
 * the identity, so rem-home keeps no session.
 */
final class HeaderAuthenticationMode implements AuthenticationModeConfigurer {

    private final RemHomeProperties properties;

    HeaderAuthenticationMode(RemHomeProperties properties) {
        this.properties = properties;
    }

    @Override
    public void configure(HttpSecurity http) {
        var headers = properties.auth().header();
        var provider = new PreAuthenticatedAuthenticationProvider();
        provider.setPreAuthenticatedUserDetailsService(
                new HeaderAuthenticationUserDetailsService(properties.adminGroupName()));

        var filter = new RequestHeaderAuthenticationFilter();
        filter.setPrincipalRequestHeader(headers.user());
        filter.setExceptionIfHeaderMissing(false);
        filter.setAuthenticationDetailsSource(new HeaderIdentityDetails.Source(headers));
        filter.setAuthenticationManager(new ProviderManager(provider));
        filter.setSecurityContextRepository(new RequestAttributeSecurityContextRepository());

        http.addFilterAt(filter, AbstractPreAuthenticatedProcessingFilter.class)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(requestCache -> requestCache.requestCache(new NullRequestCache()));
    }

    /** Without identity headers there is nothing rem-home can do: the proxy is responsible for the login. */
    @Override
    public AuthenticationEntryPoint browserEntryPoint() {
        return new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
    }

    @Override
    public SimpleUrlLogoutSuccessHandler logoutSuccessHandler() {
        var handler = new SimpleUrlLogoutSuccessHandler();
        handler.setDefaultTargetUrl(properties.logoutUrl());
        handler.setAlwaysUseDefaultTargetUrl(true);
        return handler;
    }
}
