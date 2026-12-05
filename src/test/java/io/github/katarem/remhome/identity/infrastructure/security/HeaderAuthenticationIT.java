package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.NestedTestConfiguration.EnclosingConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@HeaderModeIntegrationTest
class HeaderAuthenticationIT {

    private static final String UNTRUSTED_PEER = "203.0.113.7";

    @Autowired
    private MockMvcTester mockMvc;

    static RequestPostProcessor fromPeer(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    @Test
    void should_return_identity_from_headers_when_request_comes_from_trusted_proxy() {
        // when
        var response = mockMvc.get()
                .uri("/api/me")
                .header("Remote-User", "alice")
                .header("Remote-Groups", "jellyfin_user,ops")
                .header("Remote-Name", "Alice Liddell")
                .header("Remote-Email", "alice@example.com")
                .exchange();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                {
                  "username": "alice",
                  "displayName": "Alice Liddell",
                  "email": "alice@example.com",
                  "groups": ["jellyfin_user", "ops"],
                  "admin": false,
                  "accountUrl": "https://auth.example.com/settings"
                }
                """);
    }

    @Test
    void should_ignore_identity_headers_when_request_comes_from_untrusted_peer() {
        // when
        var response = mockMvc.get()
                .uri("/api/me")
                .header("Remote-User", "alice")
                .header("Remote-Groups", HeaderModeIntegrationTest.ADMIN_GROUP)
                .with(fromPeer(UNTRUSTED_PEER))
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void should_answer_401_problem_when_user_header_is_missing() {
        // when
        var response = mockMvc.get().uri("/api/me").exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response).bodyJson().extractingPath("$.status").isEqualTo(401);
        assertThat(response).bodyJson().extractingPath("$.instance").isEqualTo("/api/me");
    }

    @Test
    void should_answer_401_when_user_header_is_blank() {
        // when
        var response = mockMvc.get().uri("/api/me").header("Remote-User", "  ").exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void should_split_groups_header_and_skip_empty_entries() {
        // when
        var response = mockMvc.get()
                .uri("/api/me")
                .header("Remote-User", "alice")
                .header("Remote-Groups", "a, b ,,c")
                .exchange();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).bodyJson().extractingPath("$.groups").asArray().containsExactly("a", "b", "c");
    }

    @Test
    void should_default_optional_attributes_when_only_user_header_is_sent() {
        // when
        var response = mockMvc.get().uri("/api/me").header("Remote-User", "bob").exchange();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                {"username": "bob", "displayName": "bob", "email": null, "groups": [], "admin": false}
                """);
    }

    @Test
    void should_decode_utf8_display_name_when_container_reads_header_as_latin1() {
        // given: the bytes of a UTF-8 header as Tomcat exposes them (ISO-8859-1)
        var rawName = new String("José Núñez".getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);

        // when
        var response = mockMvc.get()
                .uri("/api/me")
                .header("Remote-User", "jose")
                .header("Remote-Name", rawName)
                .exchange();

        // then
        assertThat(response).bodyJson().extractingPath("$.displayName").isEqualTo("José Núñez");
    }

    @Test
    void should_flag_admin_when_user_belongs_to_configured_admin_group() {
        // when
        var response = mockMvc.get()
                .uri("/api/me")
                .header("Remote-User", "root")
                .header("Remote-Groups", "users," + HeaderModeIntegrationTest.ADMIN_GROUP)
                .exchange();

        // then
        assertThat(response).bodyJson().extractingPath("$.admin").isEqualTo(true);
    }

    @Test
    void should_forbid_admin_api_when_user_is_not_in_admin_group() {
        // when
        var response = mockMvc.get()
                .uri("/api/admin/apps")
                .header("Remote-User", "alice")
                .header("Remote-Groups", "rem_home_admin")
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response).bodyJson().extractingPath("$.status").isEqualTo(403);
    }

    @Test
    void should_let_admin_group_members_through_admin_api_guard() {
        // when: no admin endpoint exists yet, so passing the guard means reaching the 404 of the dispatcher
        var response = mockMvc.get()
                .uri("/api/admin/apps")
                .header("Remote-User", "root")
                .header("Remote-Groups", HeaderModeIntegrationTest.ADMIN_GROUP)
                .exchange();

        // then
        assertThat(response.getResponse().getStatus())
                .isNotIn(HttpStatus.UNAUTHORIZED.value(), HttpStatus.FORBIDDEN.value());
    }

    @Test
    void should_not_create_a_session_when_authenticating_with_headers() {
        // when
        var response =
                mockMvc.get().uri("/api/me").header("Remote-User", "alice").exchange();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response.getMvcResult().getRequest().getSession(false)).isNull();
    }

    @Test
    void should_keep_health_endpoint_public() {
        // when
        var response = mockMvc.get()
                .uri("/actuator/health")
                .with(fromPeer(UNTRUSTED_PEER))
                .exchange();

        // then
        assertThat(response).hasStatusOk();
    }

    @Test
    void should_send_security_headers() {
        // when
        var response =
                mockMvc.get().uri("/api/me").header("Remote-User", "alice").exchange();

        // then
        assertThat(response).headers().hasValue("Referrer-Policy", "same-origin");
        assertThat(response.getResponse().getHeader("Content-Security-Policy"))
                .contains("default-src 'self'")
                .contains("frame-ancestors 'self'");
    }

    @Nested
    @NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
    @HeaderModeIntegrationTest
    @TestPropertySource(
            properties = {
                "rem-home.auth.header.user=X-Auth-User",
                "rem-home.auth.header.groups=X-Auth-Groups",
                "rem-home.auth.header.groups-separator=|"
            })
    class CustomHeaderNames {

        @Autowired
        private MockMvcTester mockMvc;

        @Test
        void should_read_identity_from_configured_header_names() {
            // when
            var response = mockMvc.get()
                    .uri("/api/me")
                    .header("X-Auth-User", "alice")
                    .header("X-Auth-Groups", "jellyfin_user|ops")
                    .exchange();

            // then
            assertThat(response).hasStatusOk();
            assertThat(response).bodyJson().extractingPath("$.username").isEqualTo("alice");
            assertThat(response)
                    .bodyJson()
                    .extractingPath("$.groups")
                    .asArray()
                    .containsExactly("jellyfin_user", "ops");
        }

        @Test
        void should_ignore_default_header_names_when_custom_names_are_configured() {
            // when
            var response =
                    mockMvc.get().uri("/api/me").header("Remote-User", "alice").exchange();

            // then
            assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
        }

        @Test
        void should_ignore_custom_identity_headers_when_request_comes_from_untrusted_peer() {
            // when
            var response = mockMvc.get()
                    .uri("/api/me")
                    .header("X-Auth-User", "alice")
                    .with(fromPeer(UNTRUSTED_PEER))
                    .exchange();

            // then
            assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
        }
    }
}
