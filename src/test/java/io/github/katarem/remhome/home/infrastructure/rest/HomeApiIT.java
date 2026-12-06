package io.github.katarem.remhome.home.infrastructure.rest;

import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static io.github.katarem.remhome.support.ResponseBodies.bodyOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.support.AdminApps;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderIdentity;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.TestImages;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** {@code GET /api/home}: only the apps of the user's groups (or without groups) ever leave the server. */
@HeaderModeIntegrationTest
class HomeApiIT {

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void createCatalog() {
        databaseCleaner.clean();
        AdminApps.create(mockMvc, AdminApps.appJson("Public", "https://public.example.com"));
        AdminApps.create(mockMvc, AdminApps.appJson("Jellyfin", "https://jellyfin.example.com", "jellyfin_user"));
        AdminApps.create(mockMvc, AdminApps.appJson("Ops", "https://ops.example.com", "ops"));
    }

    private MvcTestResult homeOf(String username, String... groups) {
        return mockMvc.get()
                .uri("/api/home")
                .with(HeaderIdentity.user(username, groups))
                .exchange();
    }

    static List<String> appNames(MvcTestResult response) {
        assertThat(response).hasStatusOk();
        return JsonPath.read(bodyOf(response), "$.apps[*].name");
    }

    @Test
    void should_list_public_apps_and_apps_of_user_groups_only() {
        // when
        var response = homeOf("alice", "jellyfin_user");

        // then
        assertThat(appNames(response)).containsExactly("Jellyfin", "Public");
    }

    @Test
    void should_list_only_apps_without_groups_when_user_has_no_groups() {
        // when
        var response = homeOf("guest");

        // then
        assertThat(appNames(response)).containsExactly("Public");
    }

    @Test
    void should_list_apps_of_every_group_of_the_user() {
        // when
        var response = homeOf("bob", "ops", "jellyfin_user");

        // then
        assertThat(appNames(response)).containsExactly("Jellyfin", "Ops", "Public");
    }

    @Test
    void should_not_show_apps_of_other_groups_to_admins() {
        // when
        var response = homeOf("root", HeaderModeIntegrationTest.ADMIN_GROUP);

        // then
        assertThat(appNames(response)).containsExactly("Public");
    }

    @Test
    void should_match_group_names_case_sensitively() {
        // when
        var response = homeOf("alice", "Jellyfin_User");

        // then
        assertThat(appNames(response)).containsExactly("Public");
    }

    @Test
    void should_never_include_hidden_apps_or_required_groups_in_the_response() {
        // when
        var body = bodyOf(homeOf("alice", "jellyfin_user"));

        // then
        assertThat(body).doesNotContain("Ops", "ops.example.com", "requiredGroups", "jellyfin_user");
    }

    @Test
    void should_never_include_icon_of_hidden_app_in_the_response() {
        // given: Ops (group "ops") gets an uploaded icon
        var opsId = AdminApps.create(mockMvc, AdminApps.appJson("Ops Panel", "https://panel.example.com", "ops"));
        var upload = mockMvc.put()
                .uri("/api/admin/apps/{id}/icon", opsId)
                .multipart()
                .file(TestImages.file("icon.png", TestImages.PNG))
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();
        assertThat(upload).hasStatusOk();
        String iconUrl = JsonPath.read(bodyOf(upload), "$.icon.imageUrl");

        // when
        var hidden = bodyOf(homeOf("alice", "jellyfin_user"));
        var visible = bodyOf(homeOf("bob", "ops"));

        // then
        assertThat(hidden).doesNotContain(iconUrl, opsId.toString(), "Ops Panel");
        assertThat(visible).contains(iconUrl);
    }

    @Test
    void should_order_apps_by_sort_order_then_name() {
        // given
        AdminApps.create(mockMvc, """
                {"name": "Zulu", "url": "https://zulu.example.com", "sortOrder": -1, "iconMode": "AUTO"}
                """);
        AdminApps.create(mockMvc, """
                {"name": "Alpha", "url": "https://alpha.example.com", "sortOrder": 5, "iconMode": "AUTO"}
                """);

        // when
        var response = homeOf("guest");

        // then
        assertThat(appNames(response)).containsExactly("Zulu", "Public", "Alpha");
    }

    @Test
    void should_return_tile_fields_and_settings() {
        // given
        jdbcClient
                .sql("update settings set welcome_message = 'Hi {name}!' where id = 1")
                .update();

        // when
        var response = homeOf("guest");

        // then
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                {
                  "welcomeMessage": "Hi {name}!",
                  "wallpaperUrl": null,
                  "apps": [{
                    "name": "Public",
                    "url": "https://public.example.com",
                    "description": "",
                    "openInNewTab": false,
                    "iconUrl": null
                  }]
                }
                """);
        assertThat(response).bodyJson().extractingPath("$.apps[0].id").isNotNull();
    }

    @Test
    void should_reject_home_when_user_is_not_authenticated() {
        // when
        var response = mockMvc.get().uri("/api/home").exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
