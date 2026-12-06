package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.HeaderModeServerIntegrationTest;
import io.github.katarem.remhome.support.ServerHttp;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

/**
 * A client that reaches rem-home directly over TCP (here 127.0.0.1, while only 10.9.9.9 is a trusted proxy) cannot
 * forge an identity or forwarded headers, whatever the spelling of the header names or the claims about its address.
 */
@HeaderModeServerIntegrationTest
@TestPropertySource(properties = "rem-home.trusted-proxies=" + UntrustedPeerServerIT.TRUSTED_PROXY)
class UntrustedPeerServerIT {

    static final String TRUSTED_PROXY = "10.9.9.9/32";

    @LocalServerPort
    private int port;

    private ServerHttp http;

    @BeforeEach
    void setUp() {
        http = new ServerHttp(port);
    }

    private static Map<String, String> forgedAdmin(String userHeader, String groupsHeader) {
        var headers = new LinkedHashMap<String, String>();
        headers.put(userHeader, "root");
        headers.put(groupsHeader, HeaderModeIntegrationTest.ADMIN_GROUP);
        return headers;
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/me", "/api/home", "/api/admin/apps", "/api/admin/settings", "/v3/api-docs", "/"})
    void should_ignore_forged_identity_headers_when_peer_is_not_a_trusted_proxy(String path) {
        // when
        var response = http.rawGet(path, forgedAdmin("Remote-User", "Remote-Groups"));

        // then
        assertThat(response.status()).isEqualTo(401);
    }

    @ParameterizedTest
    @ValueSource(strings = {"remote-user", "REMOTE-USER", "rEmOtE-uSeR"})
    void should_ignore_forged_identity_headers_whatever_the_case_of_their_names(String userHeader) {
        // when
        var response = http.rawGet("/api/me", forgedAdmin(userHeader, userHeader.replace("user", "groups")));

        // then
        assertThat(response.status()).isEqualTo(401);
    }

    @ParameterizedTest
    @ValueSource(strings = {"X-Forwarded-For: 10.9.9.9", "Forwarded: for=10.9.9.9", "X-Real-IP: 10.9.9.9"})
    void should_ignore_forged_identity_when_peer_claims_to_be_the_trusted_proxy(String addressClaim) {
        // given
        var headers = forgedAdmin("Remote-User", "Remote-Groups");
        var claim = addressClaim.split(": ", 2);
        headers.put(claim[0], claim[1]);

        // when
        var response = http.rawGet("/api/me", headers);

        // then
        assertThat(response.status()).isEqualTo(401);
    }

    @Test
    void should_ignore_forwarded_prefix_when_peer_is_not_a_trusted_proxy() {
        // when
        var response = http.rawGet(
                "/api/me",
                Map.of(
                        "X-Forwarded-Prefix", "/evil",
                        "X-Forwarded-Proto", "https",
                        "X-Forwarded-Host", "evil.example.com"));

        // then: the problem reports the path rem-home really received
        assertThat(response.status()).isEqualTo(401);
        assertThat((String) JsonPath.read(response.body(), "$.instance")).isEqualTo("/api/me");
    }

    @Test
    void should_keep_health_endpoint_public_when_peer_is_not_a_trusted_proxy() {
        // when
        var response = http.rawGet("/actuator/health", Map.of());

        // then
        assertThat(response.status()).isEqualTo(200);
        assertThat((String) JsonPath.read(response.body(), "$.status")).isEqualTo("UP");
    }
}
