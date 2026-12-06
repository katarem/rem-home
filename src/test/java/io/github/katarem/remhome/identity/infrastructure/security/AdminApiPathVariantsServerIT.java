package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.support.AdminApps;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.HeaderModeServerIntegrationTest;
import io.github.katarem.remhome.support.ServerHttp;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * The admin API cannot be reached by a regular user through another spelling of its URL (as Tomcat, Spring Security
 * and Spring MVC each parse it), so the apps of other groups never leave the server.
 */
@HeaderModeServerIntegrationTest
class AdminApiPathVariantsServerIT {

    private static final Map<String, String> ALICE = Map.of("Remote-User", "alice", "Remote-Groups", "jellyfin_user");
    private static final Map<String, String> ADMIN =
            Map.of("Remote-User", "root", "Remote-Groups", HeaderModeIntegrationTest.ADMIN_GROUP);

    @LocalServerPort
    private int port;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    private ServerHttp http;

    private String opsId;

    @BeforeEach
    void createHiddenApp() throws Exception {
        databaseCleaner.clean();
        http = new ServerHttp(port);
        var created =
                http.postJson("/api/admin/apps", AdminApps.appJson("Ops", "https://ops.example.com", "ops"), ADMIN);
        assertThat(created.statusCode()).isEqualTo(201);
        opsId = JsonPath.read(created.body(), "$.id");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/api/admin/apps",
                "/api/admin/apps/",
                "/api/admin/apps?page=1",
                "/api/admin/apps;jsessionid=1",
                "/api;x=1/admin/apps",
                "/api//admin/apps",
                "/api/./admin/apps",
                "/api/home/../admin/apps",
                "/api/home/%2e%2e/admin/apps",
                "/api/%61dmin/apps",
                "/api/admin%2Fapps",
                "/api/ADMIN/apps",
                "/API/admin/apps",
                "/api/admin/apps.json",
                "/api/admin/apps/{id}",
                "/api/admin/apps/{id}/",
                "/api/admin/apps//{id}",
                "/api/%61dmin/apps/{id}"
            })
    void should_never_return_hidden_apps_to_regular_user_whatever_the_spelling_of_admin_url(String pathTemplate) {
        // when
        var response = http.rawGet(pathTemplate.replace("{id}", opsId), ALICE);

        // then
        assertThat(response.status()).as(response.headers()).isBetween(400, 499);
        assertThat(response.body()).doesNotContain("Ops", "ops.example.com", "\"ops\"");
    }

    @Test
    void should_return_hidden_apps_to_admin() {
        // when: the control case, proving the assertions above can fail
        var list = http.rawGet("/api/admin/apps", ADMIN);
        var app = http.rawGet("/api/admin/apps/" + opsId, ADMIN);

        // then
        assertThat(list.status()).isEqualTo(200);
        assertThat(list.body()).contains("Ops", "ops.example.com");
        assertThat(app.status()).isEqualTo(200);
        assertThat(app.body()).contains("Ops");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/me", "/api/home", "/v3/api-docs", "/", "/admin/apps", "/actuator/info"})
    void should_not_mention_hidden_apps_in_any_response_to_regular_user(String path) {
        // when
        var headers = new HashMap<>(ALICE);
        headers.put("Accept", "text/html,application/json");
        var response = http.rawGet(path, headers);

        // then
        assertThat(response.status()).as(path).isEqualTo(200);
        assertThat(response.body()).as(path).doesNotContain("Ops", "ops.example.com", opsId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/env", "/actuator/configprops", "/actuator/beans", "/actuator/heapdump"})
    void should_not_expose_actuator_endpoints_other_than_health_and_info(String path) {
        // when
        var response = http.rawGet(path, ADMIN);

        // then
        assertThat(response.status()).as(path).isEqualTo(404);
    }

    @Test
    void should_apply_forwarded_prefix_when_peer_is_a_trusted_proxy() {
        // when: the counterpart of UntrustedPeerServerIT, the server peer 127.0.0.1 is trusted here
        var response = http.rawGet("/api/me", Map.of("X-Forwarded-Prefix", "/home"));

        // then
        assertThat(response.status()).isEqualTo(401);
        assertThat((String) JsonPath.read(response.body(), "$.instance")).isEqualTo("/home/api/me");
    }
}
