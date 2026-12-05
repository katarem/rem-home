package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.OidcLoginFlow;
import io.github.katarem.remhome.support.OidcModeIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** {@code X-Forwarded-*} headers are applied only when the TCP peer is a trusted proxy (127.0.0.1 by default). */
@OidcModeIntegrationTest
class ForwardedHeadersIT {

    private static final String UNTRUSTED_PEER = "203.0.113.7";

    @Autowired
    private MockMvcTester mockMvc;

    @Test
    void should_build_public_redirect_uri_from_forwarded_headers_when_peer_is_trusted() {
        // when
        var response = startLoginBehindProxy("127.0.0.1");

        // then
        assertThat(redirectUriOf(response)).isEqualTo("https://home.example.com/home/login/oauth2/code/rem-home");
    }

    @Test
    void should_ignore_forwarded_headers_when_peer_is_not_trusted() {
        // when
        var response = startLoginBehindProxy(UNTRUSTED_PEER);

        // then
        assertThat(redirectUriOf(response)).isEqualTo("http://localhost/login/oauth2/code/rem-home");
    }

    @Test
    void should_ignore_rfc7239_forwarded_header_when_peer_is_not_trusted() {
        // when
        var response = mockMvc.get()
                .uri(OidcLoginFlow.AUTHORIZATION_PATH)
                .header("Forwarded", "proto=https;host=evil.example.com")
                .with(HeaderAuthenticationIT.fromPeer(UNTRUSTED_PEER))
                .exchange();

        // then
        assertThat(redirectUriOf(response)).isEqualTo("http://localhost/login/oauth2/code/rem-home");
    }

    @Test
    void should_redirect_to_login_under_forwarded_prefix_when_peer_is_trusted() {
        // when
        var response = mockMvc.get()
                .uri("/admin")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "home.example.com")
                .header("X-Forwarded-Prefix", "/home")
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.FOUND);
        assertThat(response.getResponse().getRedirectedUrl())
                .isEqualTo("https://home.example.com/home" + OidcLoginFlow.AUTHORIZATION_PATH);
    }

    private MvcTestResult startLoginBehindProxy(String peer) {
        return mockMvc.get()
                .uri(OidcLoginFlow.AUTHORIZATION_PATH)
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "home.example.com")
                .header("X-Forwarded-Prefix", "/home")
                .with(HeaderAuthenticationIT.fromPeer(peer))
                .exchange();
    }

    private static String redirectUriOf(MvcTestResult response) {
        assertThat(response).hasStatus(HttpStatus.FOUND);
        return OidcLoginFlow.queryParameters(response.getResponse().getRedirectedUrl())
                .getFirst("redirect_uri");
    }
}
