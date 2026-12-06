package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.HeaderModeServerIntegrationTest;
import jakarta.servlet.ServletContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Without an https public URL (local development over plain http) the session cookie is not forced to Secure. */
@HeaderModeServerIntegrationTest
class SessionCookieServerIT {

    @Autowired
    private ServletContext servletContext;

    @Test
    void should_not_force_secure_session_cookie_when_public_url_is_not_https() {
        assertThat(servletContext.getSessionCookieConfig().isSecure()).isFalse();
    }
}
