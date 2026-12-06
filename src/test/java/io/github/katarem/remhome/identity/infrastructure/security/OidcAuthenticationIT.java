package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.OidcLoginFlow;
import io.github.katarem.remhome.support.OidcModeIntegrationTest;
import io.github.katarem.remhome.support.OidcProviderMock;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@OidcModeIntegrationTest
class OidcAuthenticationIT {

    private static final String ISSUER_PATH = OidcProviderMock.ISSUER_PATH;

    @Autowired
    private MockMvcTester mockMvc;

    @Test
    void should_redirect_browser_navigation_to_login_when_not_authenticated() {
        // when
        var response = mockMvc.get().uri("/").accept(MediaType.TEXT_HTML).exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.FOUND);
        assertThat(response.getResponse().getRedirectedUrl()).endsWith(OidcLoginFlow.AUTHORIZATION_PATH);
    }

    @Test
    void should_answer_401_problem_instead_of_redirect_when_api_is_not_authenticated() {
        // when
        var response = mockMvc.get().uri("/api/me").exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void should_redirect_to_discovered_authorization_endpoint_with_pkce_and_configured_scopes() {
        // when
        var response = mockMvc.get().uri(OidcLoginFlow.AUTHORIZATION_PATH).exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.FOUND);
        var location = response.getResponse().getRedirectedUrl();
        assertThat(location).startsWith(OidcProviderMock.instance().issuer(ISSUER_PATH) + "/authorize?");
        var parameters = OidcLoginFlow.queryParameters(location);
        assertThat(parameters.getFirst("response_type")).isEqualTo("code");
        assertThat(parameters.getFirst("client_id")).isEqualTo(OidcProviderMock.CLIENT_ID);
        assertThat(parameters.getFirst("scope").split(" ")).contains("openid", "profile", "email", "groups");
        assertThat(parameters.getFirst("code_challenge_method")).isEqualTo("S256");
        assertThat(parameters.getFirst("code_challenge")).isNotBlank();
        assertThat(parameters.getFirst("nonce")).isNotBlank();
        assertThat(parameters.getFirst("redirect_uri")).isEqualTo("http://localhost/login/oauth2/code/rem-home");
    }

    @Test
    void should_read_groups_from_configured_claim_when_login_completes() {
        // given
        var claims = Map.<String, Object>of(
                "sub",
                "a1b2",
                "preferred_username",
                "alice",
                "name",
                "Alice Liddell",
                "email",
                "alice@example.com",
                "groups",
                List.of("not_the_configured_claim"),
                OidcModeIntegrationTest.GROUPS_CLAIM,
                List.of("jellyfin_user", "ops"));

        // when
        var login = OidcLoginFlow.login(mockMvc, ISSUER_PATH, claims);
        var me = mockMvc.get().uri("/api/me").session(login.session()).exchange();

        // then
        assertThat(me).hasStatusOk();
        assertThat(me).bodyJson().isLenientlyEqualTo("""
                {
                  "username": "alice",
                  "displayName": "Alice Liddell",
                  "email": "alice@example.com",
                  "groups": ["jellyfin_user", "ops"],
                  "admin": false
                }
                """);
    }

    @Test
    void should_send_pkce_verifier_matching_the_challenge_when_exchanging_the_code() {
        // when
        var login = OidcLoginFlow.login(mockMvc, ISSUER_PATH, Map.of("sub", "a1b2", "preferred_username", "alice"));

        // then
        var tokenRequest = OidcLoginFlow.queryParameters(
                "http://token?" + OidcProviderMock.instance().lastTokenRequestBody(ISSUER_PATH));
        assertThat(tokenRequest.getFirst("grant_type")).isEqualTo("authorization_code");
        var codeVerifier = tokenRequest.getFirst("code_verifier");
        assertThat(codeVerifier).isNotBlank();
        assertThat(s256(codeVerifier)).isEqualTo(login.authorizationParameters().getFirst("code_challenge"));
    }

    @Test
    void should_grant_admin_when_configured_groups_claim_contains_admin_group() {
        // given
        var claims = Map.<String, Object>of(
                "sub",
                "c3d4",
                "preferred_username",
                "root",
                OidcModeIntegrationTest.GROUPS_CLAIM,
                List.of(OidcModeIntegrationTest.ADMIN_GROUP));

        // when
        var login = OidcLoginFlow.login(mockMvc, ISSUER_PATH, claims);
        var me = mockMvc.get().uri("/api/me").session(login.session()).exchange();
        var adminApi =
                mockMvc.get().uri("/api/admin/apps").session(login.session()).exchange();

        // then
        assertThat(me).bodyJson().extractingPath("$.admin").isEqualTo(true);
        assertThat(adminApi.getResponse().getStatus())
                .isNotIn(HttpStatus.UNAUTHORIZED.value(), HttpStatus.FORBIDDEN.value());
    }

    @Test
    void should_forbid_admin_api_when_user_is_not_in_admin_group() {
        // given
        var login = OidcLoginFlow.login(mockMvc, ISSUER_PATH, Map.of("sub", "e5f6", "preferred_username", "bob"));

        // when
        var adminApi =
                mockMvc.get().uri("/api/admin/apps").session(login.session()).exchange();

        // then
        assertThat(adminApi).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void should_ignore_forward_auth_identity_headers_when_mode_is_oidc() {
        // when: 127.0.0.1 is a trusted proxy, but identity headers only count in header mode
        var response = mockMvc.get()
                .uri("/api/me")
                .header("Remote-User", "root")
                .header("Remote-Groups", OidcModeIntegrationTest.ADMIN_GROUP)
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void should_keep_oidc_identity_when_request_also_carries_forward_auth_headers() {
        // given
        var login = OidcLoginFlow.login(
                mockMvc,
                ISSUER_PATH,
                Map.of(
                        "sub",
                        "i9j0",
                        "preferred_username",
                        "alice",
                        OidcModeIntegrationTest.GROUPS_CLAIM,
                        List.of("jellyfin_user")));

        // when
        var me = mockMvc.get()
                .uri("/api/me")
                .session(login.session())
                .header("Remote-User", "root")
                .header("Remote-Groups", OidcModeIntegrationTest.ADMIN_GROUP)
                .exchange();
        var adminApi = mockMvc.get()
                .uri("/api/admin/apps")
                .session(login.session())
                .header("Remote-User", "root")
                .header("Remote-Groups", OidcModeIntegrationTest.ADMIN_GROUP)
                .exchange();

        // then
        assertThat(me).bodyJson().isLenientlyEqualTo("""
                {"username": "alice", "groups": ["jellyfin_user"], "admin": false}
                """);
        assertThat(adminApi).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void should_fall_back_to_subject_and_no_groups_when_claims_are_missing() {
        // when
        var login = OidcLoginFlow.login(mockMvc, ISSUER_PATH, Map.of("sub", "g7h8"));
        var me = mockMvc.get().uri("/api/me").session(login.session()).exchange();

        // then
        assertThat(me).bodyJson().isLenientlyEqualTo("""
                {"username": "g7h8", "displayName": "g7h8", "email": null, "groups": [], "admin": false}
                """);
    }

    private static String s256(String codeVerifier) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException missingAlgorithm) {
            throw new IllegalStateException(missingAlgorithm);
        }
    }
}
