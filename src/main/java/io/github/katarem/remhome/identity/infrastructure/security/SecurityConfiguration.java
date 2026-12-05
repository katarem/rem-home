package io.github.katarem.remhome.identity.infrastructure.security;

import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcherEntry;
import tools.jackson.databind.json.JsonMapper;

/**
 * Security rules shared by both authentication modes; the mode-specific part comes from the
 * {@link AuthenticationModeConfigurer} bean of {@link HeaderSecurityConfiguration} or {@link OidcSecurityConfiguration}.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    static final RequestMatcher API_REQUESTS = PathPatternRequestMatcher.pathPattern("/api/**");

    private static final String CONTENT_SECURITY_POLICY = "default-src 'self'; img-src 'self' data:; "
            + "style-src 'self' 'unsafe-inline'; frame-ancestors 'self'; form-action 'self'";

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, AuthenticationModeConfigurer authenticationMode, JsonMapper jsonMapper) {
        var apiProblems = new ApiProblemHandler(jsonMapper);
        var logoutSuccessHandler = authenticationMode.logoutSuccessHandler();
        logoutSuccessHandler.setRedirectStrategy(new JsonRedirectStrategy(jsonMapper));

        http.authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info")
                        .permitAll()
                        .requestMatchers("/api/admin/**")
                        .hasRole(RemHomeAuthorities.ADMIN_ROLE)
                        .anyRequest()
                        .authenticated())
                .csrf(csrf -> csrf.spa())
                .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new DelegatingAuthenticationEntryPoint(
                                authenticationMode.browserEntryPoint(),
                                List.of(new RequestMatcherEntry<>(API_REQUESTS, apiProblems))))
                        .accessDeniedHandler(apiProblems))
                .logout(logout -> logout.logoutRequestMatcher(
                                PathPatternRequestMatcher.pathPattern(HttpMethod.POST, "/logout"))
                        .logoutSuccessHandler(logoutSuccessHandler))
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.SAME_ORIGIN))
                        .frameOptions(frameOptions -> frameOptions.sameOrigin()));
        authenticationMode.configure(http);
        return http.build();
    }

    /** There are no local accounts; this also stops Spring Boot from generating a default user and password. */
    @Bean
    UserDetailsService noLocalAccounts() {
        return new InMemoryUserDetailsManager();
    }
}
