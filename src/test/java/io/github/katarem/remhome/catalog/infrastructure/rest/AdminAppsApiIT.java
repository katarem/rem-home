package io.github.katarem.remhome.catalog.infrastructure.rest;

import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static io.github.katarem.remhome.support.ResponseBodies.bodyOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.catalog.domain.AppIconSourceChanged;
import io.github.katarem.remhome.catalog.domain.AppId;
import io.github.katarem.remhome.support.AdminApps;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderIdentity;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@HeaderModeIntegrationTest
@RecordApplicationEvents
class AdminAppsApiIT {

    private static final String JELLYFIN = """
            {
              "name": "Jellyfin",
              "url": "https://jellyfin.example.com",
              "description": "Movies and series",
              "requiredGroups": ["media", "family"],
              "sortOrder": 3,
              "iconMode": "DASHBOARD_ICON",
              "iconRef": "jellyfin"
            }
            """;

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private ApplicationEvents events;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    private MvcTestResult post(String json) {
        return mockMvc.post()
                .uri("/api/admin/apps")
                .with(HeaderIdentity.admin())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    private MvcTestResult put(UUID id, String json) {
        return mockMvc.put()
                .uri("/api/admin/apps/{id}", id)
                .with(HeaderIdentity.admin())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    private MvcTestResult get(UUID id) {
        return mockMvc.get()
                .uri("/api/admin/apps/{id}", id)
                .with(HeaderIdentity.admin())
                .exchange();
    }

    private long iconEventsFor(UUID id) {
        return events.stream(AppIconSourceChanged.class)
                .filter(event -> event.appId().equals(new AppId(id)))
                .count();
    }

    @Test
    void should_create_app_and_return_201_with_location() {
        // when
        var response = post(JELLYFIN);

        // then
        assertThat(response).hasStatus(HttpStatus.CREATED);
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                {
                  "name": "Jellyfin",
                  "url": "https://jellyfin.example.com",
                  "description": "Movies and series",
                  "requiredGroups": ["family", "media"],
                  "sortOrder": 3,
                  "openInNewTab": false,
                  "icon": {"mode": "DASHBOARD_ICON", "ref": "jellyfin", "imageUrl": null, "updatedAt": null}
                }
                """);
        String id = JsonPath.read(bodyOf(response), "$.id");
        assertThat(response.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("http://localhost/api/admin/apps/" + id);
        assertThat(get(UUID.fromString(id))).hasStatusOk();
    }

    @Test
    void should_apply_defaults_when_optional_fields_are_missing() {
        // when
        var response = post("""
                {"name": "Public", "url": "http://public.lan", "iconMode": "AUTO"}
                """);

        // then
        assertThat(response).hasStatus(HttpStatus.CREATED);
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                {
                  "description": "",
                  "requiredGroups": [],
                  "sortOrder": 0,
                  "openInNewTab": false,
                  "icon": {"mode": "AUTO", "ref": null, "imageUrl": null, "updatedAt": null}
                }
                """);
    }

    @Test
    void should_ask_for_the_icon_when_app_is_created() {
        // when
        var id = AdminApps.create(mockMvc, JELLYFIN);

        // then
        assertThat(iconEventsFor(id)).isEqualTo(1);
    }

    @Test
    void should_persist_open_in_new_tab_and_expose_it_on_the_home() {
        // given
        var id = AdminApps.create(mockMvc, AdminApps.appJson("Public", "https://public.example.com"));

        // when
        var updated = put(id, """
                {"name": "Public", "url": "https://public.example.com", "openInNewTab": true, "iconMode": "AUTO"}
                """);

        // then
        assertThat(updated).hasStatusOk();
        assertThat(get(id)).bodyJson().extractingPath("$.openInNewTab").isEqualTo(true);
        assertThat(mockMvc.get().uri("/api/home").with(HeaderIdentity.user("guest")))
                .bodyJson()
                .extractingPath("$.apps[0].openInNewTab")
                .isEqualTo(true);
    }

    @Test
    void should_update_every_field() {
        // given
        var id = AdminApps.create(mockMvc, JELLYFIN);

        // when
        var response = put(id, """
                {
                  "name": "Jellyfin Media",
                  "url": "http://jellyfin:8096",
                  "description": "",
                  "requiredGroups": ["media"],
                  "sortOrder": -2,
                  "openInNewTab": true,
                  "iconMode": "URL",
                  "iconRef": "https://cdn.example.com/jellyfin.png"
                }
                """);

        // then
        assertThat(response).hasStatusOk();
        assertThat(get(id)).bodyJson().isLenientlyEqualTo("""
                {
                  "id": "%s",
                  "name": "Jellyfin Media",
                  "url": "http://jellyfin:8096",
                  "description": "",
                  "requiredGroups": ["media"],
                  "sortOrder": -2,
                  "openInNewTab": true,
                  "icon": {"mode": "URL", "ref": "https://cdn.example.com/jellyfin.png"}
                }
                """.formatted(id));
    }

    @Test
    void should_ask_for_a_new_icon_only_when_icon_source_changes() {
        // given
        var id = AdminApps.create(mockMvc, JELLYFIN);

        // when
        put(id, JELLYFIN.replace("Movies and series", "Films"));
        var afterDetailsChange = iconEventsFor(id);
        put(id, JELLYFIN.replace("\"iconRef\": \"jellyfin\"", "\"iconRef\": \"jellyseerr\""));

        // then
        assertThat(afterDetailsChange).isEqualTo(1);
        assertThat(iconEventsFor(id)).isEqualTo(2);
    }

    @Test
    void should_list_apps_by_sort_order_then_name_including_apps_of_any_group() {
        // given
        AdminApps.create(mockMvc, AdminApps.appJson("Ops", "https://ops.example.com", "ops"));
        AdminApps.create(mockMvc, JELLYFIN);
        AdminApps.create(mockMvc, AdminApps.appJson("Bazarr", "https://bazarr.example.com", "media"));

        // when
        var response = mockMvc.get()
                .uri("/api/admin/apps")
                .with(HeaderIdentity.admin())
                .exchange();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response)
                .bodyJson()
                .extractingPath("$[*].name")
                .asArray()
                .containsExactly("Bazarr", "Ops", "Jellyfin");
    }

    @Test
    void should_delete_app_and_answer_204() {
        // given
        var id = AdminApps.create(mockMvc, JELLYFIN);

        // when
        var response = mockMvc.delete()
                .uri("/api/admin/apps/{id}", id)
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get(id)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void should_accept_refresh_request_and_ask_for_the_icon_again() {
        // given
        var id = AdminApps.create(mockMvc, JELLYFIN);

        // when
        var response = mockMvc.post()
                .uri("/api/admin/apps/{id}/icon/refresh", id)
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.ACCEPTED);
        assertThat(iconEventsFor(id)).isEqualTo(2);
    }

    @Test
    void should_answer_404_problem_when_app_does_not_exist() {
        // given
        var id = UUID.randomUUID();

        // when
        var responses = new MvcTestResult[] {
            get(id),
            put(id, JELLYFIN),
            mockMvc.delete()
                    .uri("/api/admin/apps/{id}", id)
                    .with(HeaderIdentity.admin())
                    .with(csrf())
                    .exchange(),
            mockMvc.post()
                    .uri("/api/admin/apps/{id}/icon/refresh", id)
                    .with(HeaderIdentity.admin())
                    .with(csrf())
                    .exchange()
        };

        // then
        for (var response : responses) {
            assertThat(response).hasStatus(HttpStatus.NOT_FOUND);
            assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
            assertThat(response).bodyJson().extractingPath("$.status").isEqualTo(404);
            assertThat(response)
                    .bodyJson()
                    .extractingPath("$.detail")
                    .asString()
                    .contains(id.toString());
        }
    }

    @Test
    void should_answer_400_problem_with_every_invalid_field() {
        // when
        var response = post("""
                {
                  "name": " ",
                  "url": "ftp://files.example.com",
                  "description": "%s",
                  "requiredGroups": ["ok", "has space", "a,b"],
                  "iconMode": "DASHBOARD_ICON",
                  "iconRef": "Not A Slug"
                }
                """.formatted("d".repeat(501)));

        // then
        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response)
                .bodyJson()
                .extractingPath("$.errors[*].field")
                .asArray()
                .containsExactlyInAnyOrder(
                        "description", "iconRef", "name", "requiredGroups[1]", "requiredGroups[2]", "url");
    }

    @Test
    void should_reject_more_than_50_required_groups() {
        // given
        var groups = IntStream.rangeClosed(1, 51)
                .mapToObj(index -> "\"group" + index + "\"")
                .collect(Collectors.joining(","));

        // when
        var response = post("""
                {"name": "App", "url": "https://app.example.com", "requiredGroups": [%s], "iconMode": "AUTO"}
                """.formatted(groups));

        // then
        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(response).bodyJson().extractingPath("$.errors[0].field").isEqualTo("requiredGroups");
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "DASHBOARD_ICON | null",
                "URL | null",
                "URL | '\"javascript:alert(1)\"'",
            })
    void should_reject_icon_reference_when_it_does_not_match_icon_mode(String iconMode, String iconRef) {
        // when
        var response = post("""
                {"name": "App", "url": "https://app.example.com", "iconMode": "%s", "iconRef": %s}
                """.formatted(iconMode, iconRef));

        // then
        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(response).bodyJson().extractingPath("$.errors[0].field").isEqualTo("iconRef");
    }

    @Test
    void should_reject_upload_icon_mode_when_app_has_no_uploaded_icon() {
        // given
        var id = AdminApps.create(mockMvc, JELLYFIN);

        // when
        var created = post(AdminApps.appJson("App", "https://app.example.com").replace("AUTO", "UPLOAD"));
        var updated = put(id, JELLYFIN.replace("\"DASHBOARD_ICON\"", "\"UPLOAD\""));

        // then
        for (var response : new MvcTestResult[] {created, updated}) {
            assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
            assertThat(response).bodyJson().extractingPath("$.errors[0].field").isEqualTo("iconMode");
        }
    }

    @Test
    void should_answer_400_problem_when_body_is_not_valid_json_or_enum() {
        // when
        var malformed = post("{\"name\": ");
        var unknownMode =
                post(AdminApps.appJson("App", "https://app.example.com").replace("AUTO", "MAGIC"));
        var missingMode = post("{\"name\": \"App\", \"url\": \"https://app.example.com\"}");
        var invalidId = mockMvc.get()
                .uri("/api/admin/apps/not-a-uuid")
                .with(HeaderIdentity.admin())
                .exchange();

        // then
        for (var response : new MvcTestResult[] {malformed, unknownMode, missingMode, invalidId}) {
            assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
            assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }
    }
}
