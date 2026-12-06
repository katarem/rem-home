package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import org.springframework.boot.web.servlet.ServletContextInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Marks the session cookie ({@code JSESSIONID}, the login credential in OIDC mode) {@code Secure} when the public URL
 * is https. Behind a reverse proxy that terminates TLS, Tomcat only sees plain http and would otherwise send it without
 * {@code Secure}: forwarded headers are applied by a filter (see {@link ForwardedHeadersConfiguration}), which Tomcat's
 * own session cookie does not see. With an http or empty public URL (local development) the cookie is left as Tomcat
 * sets it, and {@code server.servlet.session.cookie.secure} still applies.
 */
@Configuration(proxyBeanMethods = false)
class SessionCookieConfiguration {

    @Bean
    ServletContextInitializer secureSessionCookieInitializer(RemHomeProperties properties) {
        var secure = properties.isPublishedOverHttps();
        return servletContext -> {
            if (secure) {
                servletContext.getSessionCookieConfig().setSecure(true);
            }
        };
    }
}
