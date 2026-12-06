package io.github.katarem.remhome.home.infrastructure.rest;

import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.AdminApps;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.OidcLoginFlow;
import io.github.katarem.remhome.support.OidcModeIntegrationTest;
import io.github.katarem.remhome.support.OidcProviderMock;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** {@code GET /api/home} filters by the groups of users authenticated with OpenID Connect ("roles" claim here). */
@OidcModeIntegrationTest
class OidcHomeApiIT {

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void createCatalog() {
        databaseCleaner.clean();
        var admin = OidcLoginFlow.login(
                mockMvc,
                OidcProviderMock.ISSUER_PATH,
                Map.of(
                        "sub",
                        "root-1",
                        OidcModeIntegrationTest.GROUPS_CLAIM,
                        List.of(OidcModeIntegrationTest.ADMIN_GROUP)));
        for (var app : List.of(
                AdminApps.appJson("Public", "https://public.example.com"),
                AdminApps.appJson("Jellyfin", "https://jellyfin.example.com", "jellyfin_user"),
                AdminApps.appJson("Ops", "https://ops.example.com", "ops"))) {
            var created = mockMvc.post()
                    .uri("/api/admin/apps")
                    .session(admin.session())
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(app)
                    .exchange();
            assertThat(created).hasStatus(HttpStatus.CREATED);
        }
    }

    @Test
    void should_filter_apps_by_groups_claim_when_user_logged_in_with_oidc() {
        // given
        var login = OidcLoginFlow.login(
                mockMvc,
                OidcProviderMock.ISSUER_PATH,
                Map.of(
                        "sub",
                        "alice-1",
                        "preferred_username",
                        "alice",
                        OidcModeIntegrationTest.GROUPS_CLAIM,
                        List.of("jellyfin_user")));

        // when
        var response = mockMvc.get().uri("/api/home").session(login.session()).exchange();

        // then
        assertThat(HomeApiIT.appNames(response)).containsExactly("Jellyfin", "Public");
    }

    @Test
    void should_not_show_apps_of_other_groups_to_oidc_admins() {
        // given
        var login = OidcLoginFlow.login(
                mockMvc,
                OidcProviderMock.ISSUER_PATH,
                Map.of(
                        "sub",
                        "root-1",
                        OidcModeIntegrationTest.GROUPS_CLAIM,
                        List.of(OidcModeIntegrationTest.ADMIN_GROUP)));

        // when
        var response = mockMvc.get().uri("/api/home").session(login.session()).exchange();

        // then
        assertThat(HomeApiIT.appNames(response)).containsExactly("Public");
    }
}
