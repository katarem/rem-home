package io.github.katarem.remhome.identity.infrastructure.security;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.logout.SimpleUrlLogoutSuccessHandler;

/** The parts of the security configuration that depend on {@code rem-home.auth.mode}. */
interface AuthenticationModeConfigurer {

    /** Adds the authentication mechanism (filters, session and request cache policies). */
    void configure(HttpSecurity http);

    /** What an unauthenticated browser navigation (not {@code /api/**}) receives. */
    AuthenticationEntryPoint browserEntryPoint();

    /** Decides where the user goes after logging out; its redirect strategy is replaced by a JSON one. */
    SimpleUrlLogoutSuccessHandler logoutSuccessHandler();
}
