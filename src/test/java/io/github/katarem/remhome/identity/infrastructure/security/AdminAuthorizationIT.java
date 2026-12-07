package io.github.katarem.remhome.identity.infrastructure.security;

import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.AdminApps;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderIdentity;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.TestImages;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Only members of the configured admin group ({@value HeaderModeIntegrationTest#ADMIN_GROUP} in these tests, not the
 * default {@code rem_home_admin}) reach {@code /api/admin/**}.
 */
@HeaderModeIntegrationTest
class AdminAuthorizationIT {

    private static final String APP_JSON = AdminApps.appJson("Jellyfin", "https://jellyfin.example.com");

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    static Stream<Arguments> adminEndpoints() {
        var id = UUID.randomUUID();
        return Stream.of(
                Arguments.of(HttpMethod.GET, "/api/admin/apps"),
                Arguments.of(HttpMethod.POST, "/api/admin/apps"),
                Arguments.of(HttpMethod.GET, "/api/admin/apps/" + id),
                Arguments.of(HttpMethod.PUT, "/api/admin/apps/" + id),
                Arguments.of(HttpMethod.DELETE, "/api/admin/apps/" + id),
                Arguments.of(HttpMethod.PUT, "/api/admin/apps/" + id + "/icon"),
                Arguments.of(HttpMethod.POST, "/api/admin/apps/" + id + "/icon/refresh"),
                Arguments.of(HttpMethod.GET, "/api/admin/settings"),
                Arguments.of(HttpMethod.PUT, "/api/admin/settings"),
                Arguments.of(HttpMethod.PUT, "/api/admin/settings/wallpaper"),
                Arguments.of(HttpMethod.DELETE, "/api/admin/settings/wallpaper"),
                Arguments.of(HttpMethod.PUT, "/api/admin/settings/favicon"),
                Arguments.of(HttpMethod.DELETE, "/api/admin/settings/favicon"));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("adminEndpoints")
    void should_forbid_admin_endpoint_when_user_is_not_in_admin_group(HttpMethod method, String path) {
        // when: a regular user, and a user of the default admin group that is not the configured one
        var regularUser = mockMvc.method(method)
                .uri(path)
                .with(HeaderIdentity.user("alice", "jellyfin_user"))
                .with(csrf())
                .exchange();
        var defaultAdminGroup = mockMvc.method(method)
                .uri(path)
                .with(HeaderIdentity.user("mallory", "rem_home_admin"))
                .with(csrf())
                .exchange();

        // then
        for (var response : new MvcTestResult[] {regularUser, defaultAdminGroup}) {
            assertThat(response).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
            assertThat(response).bodyJson().extractingPath("$.status").isEqualTo(403);
        }
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("adminEndpoints")
    void should_require_authentication_for_admin_endpoint(HttpMethod method, String path) {
        // when
        var response = mockMvc.method(method).uri(path).with(csrf()).exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void should_allow_every_admin_endpoint_when_user_is_in_configured_admin_group() {
        // given
        RequestPostProcessor admin = HeaderIdentity.admin();

        // when / then
        var id = AdminApps.create(mockMvc, APP_JSON);
        var app = "/api/admin/apps/" + id;
        assertThat(mockMvc.get().uri("/api/admin/apps").with(admin)).hasStatus(HttpStatus.OK);
        assertThat(mockMvc.get().uri(app).with(admin)).hasStatus(HttpStatus.OK);
        assertThat(mockMvc.put()
                        .uri(app)
                        .with(admin)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(APP_JSON))
                .hasStatus(HttpStatus.OK);
        assertThat(mockMvc.post().uri(app + "/icon/refresh").with(admin).with(csrf()))
                .hasStatus(HttpStatus.ACCEPTED);
        assertThat(mockMvc.put()
                        .uri(app + "/icon")
                        .multipart()
                        .file(TestImages.file("icon.png", TestImages.PNG))
                        .with(admin)
                        .with(csrf()))
                .hasStatus(HttpStatus.OK);
        assertThat(mockMvc.get().uri("/api/admin/settings").with(admin)).hasStatus(HttpStatus.OK);
        assertThat(mockMvc.put()
                        .uri("/api/admin/settings")
                        .with(admin)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"welcomeMessage\": \"Hello\"}"))
                .hasStatus(HttpStatus.OK);
        assertThat(mockMvc.put()
                        .uri("/api/admin/settings/wallpaper")
                        .multipart()
                        .file(TestImages.file("wallpaper.png", TestImages.PNG))
                        .with(admin)
                        .with(csrf()))
                .hasStatus(HttpStatus.OK);
        assertThat(mockMvc.delete()
                        .uri("/api/admin/settings/wallpaper")
                        .with(admin)
                        .with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mockMvc.put()
                        .uri("/api/admin/settings/favicon")
                        .multipart()
                        .file(TestImages.file("favicon.png", TestImages.PNG))
                        .with(admin)
                        .with(csrf()))
                .hasStatus(HttpStatus.OK);
        assertThat(mockMvc.delete()
                        .uri("/api/admin/settings/favicon")
                        .with(admin)
                        .with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mockMvc.delete().uri(app).with(admin).with(csrf())).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void should_reject_admin_changes_without_csrf_token() {
        // when
        var response = mockMvc.post()
                .uri("/api/admin/apps")
                .with(HeaderIdentity.admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content(APP_JSON)
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void should_tell_the_ui_whether_the_user_is_admin() {
        // when
        var admin = mockMvc.get().uri("/api/me").with(HeaderIdentity.admin()).exchange();
        var user = mockMvc.get()
                .uri("/api/me")
                .with(HeaderIdentity.user("alice", "rem_home_admin"))
                .exchange();

        // then
        assertThat(admin).bodyJson().extractingPath("$.admin").isEqualTo(true);
        assertThat(user).bodyJson().extractingPath("$.admin").isEqualTo(false);
    }
}
