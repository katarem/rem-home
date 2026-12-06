package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.OidcLoginFlow;
import io.github.katarem.remhome.support.OidcModeIntegrationTest;
import io.github.katarem.remhome.support.OidcProviderMock;
import jakarta.servlet.http.Cookie;
import java.io.UnsupportedEncodingException;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.NestedTestConfiguration.EnclosingConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** {@code POST /logout} answers {@code 200 {"redirectUrl"}} in both authentication modes. */
class LogoutIT {

    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

    /** The SPA reads the CSRF cookie set by the first API response. */
    private static Cookie csrfCookieOf(MvcTestResult response) {
        assertThat(response).hasStatusOk();
        var cookie = response.getResponse().getCookie(CSRF_COOKIE);
        assertThat(cookie).as("CSRF cookie of the first response").isNotNull();
        assertThat(cookie.isHttpOnly()).isFalse();
        return cookie;
    }

    @Nested
    @NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
    @HeaderModeIntegrationTest
    class HeaderMode {

        @Autowired
        private MockMvcTester mockMvc;

        @Test
        void should_return_configured_logout_url_when_logging_out() {
            // given
            var csrf = csrfCookieOf(
                    mockMvc.get().uri("/api/me").header("Remote-User", "alice").exchange());

            // when
            var response = mockMvc.post()
                    .uri("/logout")
                    .header("Remote-User", "alice")
                    .cookie(csrf)
                    .header(CSRF_HEADER, csrf.getValue())
                    .exchange();

            // then
            assertThat(response).hasStatusOk();
            assertThat(response).hasContentType(MediaType.APPLICATION_JSON);
            assertThat(response).bodyJson().isStrictlyEqualTo("""
                    {"redirectUrl": "%s"}
                    """.formatted(HeaderModeIntegrationTest.LOGOUT_URL));
        }

        @Test
        void should_reject_logout_when_csrf_token_is_missing() {
            // when
            var response =
                    mockMvc.post().uri("/logout").header("Remote-User", "alice").exchange();

            // then
            assertThat(response).hasStatus(HttpStatus.FORBIDDEN);
        }
    }

    @Nested
    @NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
    @OidcModeIntegrationTest
    class OidcProviderWithEndSessionEndpoint {

        @Autowired
        private MockMvcTester mockMvc;

        @Test
        void should_return_end_session_url_with_id_token_hint_and_invalidate_session() throws Exception {
            // given
            var session = OidcLoginFlow.login(
                            mockMvc, OidcProviderMock.ISSUER_PATH, Map.of("sub", "a1b2", "preferred_username", "alice"))
                    .session();
            var csrf =
                    csrfCookieOf(mockMvc.get().uri("/api/me").session(session).exchange());

            // when
            var response = logout(session, csrf);

            // then
            assertThat(response).hasStatusOk();
            var redirectUrl = redirectUrlOf(response);
            assertThat(redirectUrl)
                    .startsWith(OidcProviderMock.instance().issuer(OidcProviderMock.ISSUER_PATH) + "/logout?");
            var parameters = OidcLoginFlow.queryParameters(redirectUrl);
            assertThat(parameters.getFirst("id_token_hint")).isNotBlank();
            assertThat(parameters.getFirst("post_logout_redirect_uri")).isEqualTo("http://localhost/");
            assertThat(session.isInvalid()).isTrue();
            assertThat(mockMvc.get().uri("/api/me").session(session).exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
        }

        private MvcTestResult logout(MockHttpSession session, Cookie csrf) {
            return mockMvc.post()
                    .uri("/logout")
                    .session(session)
                    .cookie(csrf)
                    .header(CSRF_HEADER, csrf.getValue())
                    .exchange();
        }
    }

    @Nested
    @NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
    @OidcModeIntegrationTest
    @TestPropertySource(
            properties = OidcProviderMock.ISSUER_PATH_PROPERTY + "=" + OidcProviderMock.WITHOUT_END_SESSION_PATH)
    class OidcProviderWithoutEndSessionEndpoint {

        @Autowired
        private MockMvcTester mockMvc;

        @Test
        void should_fall_back_to_configured_logout_url() throws Exception {
            // given
            var session = OidcLoginFlow.login(
                            mockMvc,
                            OidcProviderMock.WITHOUT_END_SESSION_PATH,
                            Map.of("sub", "a1b2", "preferred_username", "alice"))
                    .session();
            var csrf =
                    csrfCookieOf(mockMvc.get().uri("/api/me").session(session).exchange());

            // when
            var response = mockMvc.post()
                    .uri("/logout")
                    .session(session)
                    .cookie(csrf)
                    .header(CSRF_HEADER, csrf.getValue())
                    .exchange();

            // then
            assertThat(response).hasStatusOk();
            assertThat(redirectUrlOf(response)).isEqualTo(OidcModeIntegrationTest.LOGOUT_URL);
            assertThat(session.isInvalid()).isTrue();
        }
    }

    private static String redirectUrlOf(MvcTestResult response) throws UnsupportedEncodingException {
        return JsonPath.read(response.getResponse().getContentAsString(), "$.redirectUrl");
    }
}
