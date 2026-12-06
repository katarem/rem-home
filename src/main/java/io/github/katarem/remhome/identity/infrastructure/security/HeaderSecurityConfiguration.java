package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Active when {@code rem-home.auth.mode=header} (forward-auth). */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "rem-home.auth.mode", havingValue = "header")
class HeaderSecurityConfiguration {

    @Bean
    AuthenticationModeConfigurer headerAuthenticationMode(RemHomeProperties properties) {
        return new HeaderAuthenticationMode(properties);
    }
}
