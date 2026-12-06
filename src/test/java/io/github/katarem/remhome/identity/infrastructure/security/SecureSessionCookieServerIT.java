package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.IconServerMock;
import io.github.katarem.remhome.support.OidcLoginFlow;
import io.github.katarem.remhome.support.OidcProviderMock;
import io.github.katarem.remhome.support.PostgresTestcontainersConfiguration;
import io.github.katarem.remhome.support.ServerHttp;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;

/**
 * OIDC mode on a real Tomcat, published at an https public URL while Tomcat itself only receives plain http (TLS
 * terminated by a reverse proxy): the session cookie, which carries the login, is still marked {@code Secure}.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
            "rem-home.auth.mode=oidc",
            "rem-home.auth.oidc.client-id=" + OidcProviderMock.CLIENT_ID,
            "rem-home.auth.oidc.client-secret=" + OidcProviderMock.CLIENT_SECRET,
            "rem-home.public-url=https://home.example.com"
        })
@ContextConfiguration(initializers = {OidcProviderMock.Initializer.class, IconServerMock.Initializer.class})
@Import({PostgresTestcontainersConfiguration.class, DatabaseCleaner.class})
class SecureSessionCookieServerIT {

    @LocalServerPort
    private int port;

    @Test
    void should_mark_session_cookie_secure_when_public_url_is_https_even_if_request_arrives_over_http() {
        // when the login starts, the authorization request is stored in a new session
        var response = new ServerHttp(port).rawGet(OidcLoginFlow.AUTHORIZATION_PATH, Map.of());

        // then
        assertThat(response.status()).isEqualTo(302);
        var sessionCookie = Arrays.stream(response.headers().split("\r\n"))
                .filter(line -> line.toLowerCase(Locale.ROOT).startsWith("set-cookie: jsessionid="))
                .findFirst();
        assertThat(sessionCookie)
                .hasValueSatisfying(cookie -> assertThat(cookie.toLowerCase(Locale.ROOT))
                        .contains("; secure")
                        .contains("; httponly"));
    }
}
