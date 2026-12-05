package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import jakarta.servlet.DispatcherType;
import java.util.EnumSet;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.ForwardedHeaderFilter;

/**
 * Registers, before any other filter, the {@link TrustedProxyFilter} and then Spring's {@link ForwardedHeaderFilter}.
 * Tomcat does not process forwarded headers ({@code server.forward-headers-strategy=none}), so
 * {@code X-Forwarded-Proto/Host/Port/Prefix} only take effect when they come from a trusted proxy.
 */
@Configuration(proxyBeanMethods = false)
class ForwardedHeadersConfiguration {

    /** Reverse proxies (Traefik, Nginx, Caddy) send the de facto {@code X-Forwarded-*} headers, not RFC 7239. */
    private static final boolean USE_STANDARD_FORWARDED_HEADER = false;

    @Bean
    FilterRegistrationBean<TrustedProxyFilter> trustedProxyFilter(RemHomeProperties properties) {
        var filter = new TrustedProxyFilter(
                TrustedProxies.of(properties.trustedProxies()),
                properties.auth().header().identityHeaderNames());
        var registration = new FilterRegistrationBean<>(filter);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.setDispatcherTypes(EnumSet.allOf(DispatcherType.class));
        return registration;
    }

    @Bean
    FilterRegistrationBean<ForwardedHeaderFilter> forwardedHeaderFilter() {
        var filter = new ForwardedHeaderFilter(USE_STANDARD_FORWARDED_HEADER);
        // X-Forwarded-Prefix tells rem-home it is served under a sub-path of the proxy (for example /home).
        filter.setUseForwardedPrefix(true);
        var registration = new FilterRegistrationBean<>(filter);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        registration.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ASYNC, DispatcherType.ERROR);
        return registration;
    }
}
