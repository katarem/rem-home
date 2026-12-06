package io.github.katarem.remhome.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.GroupName;
import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.shared.domain.InvalidValueException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class AppTest {

    private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");

    static AppDetails details(String name, String... groups) {
        return new AppDetails(
                name,
                new AppUrl("https://" + name.toLowerCase().replace(' ', '-') + ".example.com"),
                "",
                Arrays.stream(groups).map(GroupName::new).collect(Collectors.toSet()),
                0,
                false);
    }

    private static CurrentUser user(String... groups) {
        return new CurrentUser(
                "alice", null, null, Arrays.stream(groups).map(GroupName::new).collect(Collectors.toSet()));
    }

    @Nested
    class Visibility {

        @Test
        void should_be_visible_to_every_user_when_app_requires_no_group() {
            // given
            var app = App.create(details("Public"), IconMode.AUTO, null);

            // when / then
            assertThat(app.isVisibleTo(user())).isTrue();
            assertThat(app.isVisibleTo(user("ops"))).isTrue();
        }

        @Test
        void should_be_visible_when_user_belongs_to_any_required_group() {
            // given
            var app = App.create(details("Jellyfin", "jellyfin_user", "family"), IconMode.AUTO, null);

            // when / then
            assertThat(app.isVisibleTo(user("family"))).isTrue();
            assertThat(app.isVisibleTo(user("ops", "jellyfin_user"))).isTrue();
        }

        @Test
        void should_be_hidden_when_user_belongs_to_no_required_group() {
            // given
            var app = App.create(details("Ops", "ops"), IconMode.AUTO, null);

            // when / then
            assertThat(app.isVisibleTo(user())).isFalse();
            assertThat(app.isVisibleTo(user("jellyfin_user"))).isFalse();
        }

        @Test
        void should_compare_group_names_case_sensitively() {
            // given
            var app = App.create(details("Ops", "ops"), IconMode.AUTO, null);

            // when / then
            assertThat(app.isVisibleTo(user("OPS"))).isFalse();
        }
    }

    @Nested
    class Details {

        @Test
        void should_strip_name_and_default_description_when_created() {
            // when
            var details = new AppDetails(" Jellyfin ", new AppUrl("http://jellyfin:8096"), null, null, 0, false);

            // then
            assertThat(details.name()).isEqualTo("Jellyfin");
            assertThat(details.description()).isEmpty();
            assertThat(details.requiredGroups()).isEmpty();
            assertThat(details.openInNewTab()).isFalse();
        }

        @Test
        void should_sort_required_groups_by_name() {
            // when
            var details = details("Jellyfin", "media", "family", "admins");

            // then
            assertThat(details.requiredGroups())
                    .extracting(GroupName::value)
                    .containsExactly("admins", "family", "media");
        }

        @Test
        void should_reject_name_when_blank_or_longer_than_100_characters() {
            assertThatThrownBy(() -> details("  ")).isInstanceOf(InvalidValueException.class);
            assertThatThrownBy(() -> details("a".repeat(101)))
                    .isInstanceOfSatisfying(
                            InvalidValueException.class,
                            exception -> assertThat(exception.field()).isEqualTo("name"));
        }

        @Test
        void should_reject_description_when_longer_than_500_characters() {
            assertThatThrownBy(() -> new AppDetails(
                            "App", new AppUrl("https://app.example.com"), "a".repeat(501), Set.of(), 0, false))
                    .isInstanceOfSatisfying(
                            InvalidValueException.class,
                            exception -> assertThat(exception.field()).isEqualTo("description"));
        }

        @Test
        void should_reject_more_than_50_required_groups() {
            // given
            var groups = IntStream.rangeClosed(1, 51)
                    .mapToObj(index -> "group" + index)
                    .toArray(String[]::new);

            // when / then
            assertThatThrownBy(() -> details("App", groups))
                    .isInstanceOfSatisfying(
                            InvalidValueException.class,
                            exception -> assertThat(exception.field()).isEqualTo("requiredGroups"));
        }
    }

    @Nested
    class Urls {

        @Test
        void should_accept_http_and_https_urls_with_homelab_host_names() {
            assertThat(AppUrl.isValid("http://jellyfin:8096")).isTrue();
            assertThat(AppUrl.isValid("https://home.example.com/path?query=1#fragment"))
                    .isTrue();
            assertThat(AppUrl.isValid("http://my_app.lan")).isTrue();
            assertThat(AppUrl.isValid("http://192.168.1.10:8080/")).isTrue();
        }

        @Test
        void should_reject_urls_without_http_scheme_or_host() {
            assertThat(AppUrl.isValid("ftp://files.example.com")).isFalse();
            assertThat(AppUrl.isValid("javascript:alert(1)")).isFalse();
            assertThat(AppUrl.isValid("HTTPS://example.com")).isFalse();
            assertThat(AppUrl.isValid("https://")).isFalse();
            assertThat(AppUrl.isValid("https://exa mple.com")).isFalse();
            assertThat(AppUrl.isValid("/relative")).isFalse();
            assertThat(AppUrl.isValid(null)).isFalse();
        }

        @Test
        void should_reject_url_when_longer_than_2048_characters() {
            // given
            var url = "https://example.com/" + "a".repeat(2048 - "https://example.com/".length() + 1);

            // when / then
            assertThatThrownBy(() -> new AppUrl(url))
                    .isInstanceOfSatisfying(
                            InvalidValueException.class,
                            exception -> assertThat(exception.field()).isEqualTo("url"));
        }
    }

    @Nested
    class Icon {

        @Test
        void should_start_without_image_when_app_is_created() {
            // when
            var app = App.create(details("Jellyfin"), IconMode.DASHBOARD_ICON, "jellyfin");

            // then
            assertThat(app.icon()).isEqualTo(new AppIcon(IconMode.DASHBOARD_ICON, "jellyfin", null, null));
        }

        @Test
        void should_ignore_reference_when_mode_does_not_use_one() {
            // when
            var app = App.create(details("Jellyfin"), IconMode.AUTO, "jellyfin");

            // then
            assertThat(app.icon().ref()).isNull();
        }

        @Test
        void should_require_valid_dashboard_icon_name() {
            assertThatThrownBy(() -> AppIcon.fromSource(IconMode.DASHBOARD_ICON, null))
                    .isInstanceOf(InvalidValueException.class);
            assertThatThrownBy(() -> AppIcon.fromSource(IconMode.DASHBOARD_ICON, "Home Assistant"))
                    .isInstanceOfSatisfying(
                            InvalidValueException.class,
                            exception -> assertThat(exception.field()).isEqualTo("iconRef"));
        }

        @Test
        void should_require_http_url_when_mode_is_url() {
            assertThatThrownBy(() -> AppIcon.fromSource(IconMode.URL, "file:///etc/passwd"))
                    .isInstanceOfSatisfying(
                            InvalidValueException.class,
                            exception -> assertThat(exception.field()).isEqualTo("iconRef"));
        }

        @Test
        void should_reject_upload_mode_when_app_has_no_uploaded_icon() {
            // given
            var app = App.create(details("Jellyfin"), IconMode.AUTO, null);

            // when / then
            assertThatThrownBy(() -> App.create(details("Jellyfin"), IconMode.UPLOAD, null))
                    .isInstanceOfSatisfying(
                            InvalidValueException.class,
                            exception -> assertThat(exception.field()).isEqualTo("iconMode"));
            assertThatThrownBy(() -> app.update(details("Jellyfin"), IconMode.UPLOAD, null))
                    .isInstanceOf(InvalidValueException.class);
        }

        @Test
        void should_report_source_change_and_keep_image_until_a_new_one_is_obtained() {
            // given
            var image = ImageId.generate();
            var app = new App(
                    AppId.generate(),
                    details("Jellyfin"),
                    AppIcon.fromSource(IconMode.AUTO, null).withImage(image, NOW));

            // when
            var changed = app.update(details("Jellyfin"), IconMode.DASHBOARD_ICON, "jellyfin");

            // then
            assertThat(changed).isTrue();
            assertThat(app.icon()).isEqualTo(new AppIcon(IconMode.DASHBOARD_ICON, "jellyfin", image, NOW));
        }

        @Test
        void should_not_report_source_change_when_only_details_change() {
            // given
            var app = App.create(details("Jellyfin"), IconMode.DASHBOARD_ICON, "jellyfin");

            // when
            var changed = app.update(details("Jellyfin Media"), IconMode.DASHBOARD_ICON, "jellyfin");

            // then
            assertThat(changed).isFalse();
            assertThat(app.details().name()).isEqualTo("Jellyfin Media");
        }

        @Test
        void should_return_previous_image_when_icon_is_uploaded() {
            // given
            var previous = ImageId.generate();
            var uploaded = ImageId.generate();
            var app = new App(
                    AppId.generate(),
                    details("Jellyfin"),
                    AppIcon.fromSource(IconMode.AUTO, null).withImage(previous, NOW));

            // when
            var replaced = app.useUploadedIcon(uploaded, NOW);

            // then
            assertThat(replaced).contains(previous);
            assertThat(app.icon()).isEqualTo(AppIcon.uploaded(uploaded, NOW));
            assertThat(app.canRefreshIcon()).isFalse();
        }

        @Test
        void should_keep_uploaded_icon_when_updated_with_upload_mode() {
            // given
            var uploaded = ImageId.generate();
            var app = new App(AppId.generate(), details("Jellyfin"), AppIcon.uploaded(uploaded, NOW));

            // when
            var changed = app.update(details("Jellyfin"), IconMode.UPLOAD, null);

            // then
            assertThat(changed).isFalse();
            assertThat(app.icon().imageId()).isEqualTo(uploaded);
        }
    }

    @Nested
    class IconSources {

        private static AppDetails withUrl(AppDetails details, String url) {
            return new AppDetails(
                    details.name(),
                    new AppUrl(url),
                    details.description(),
                    details.requiredGroups(),
                    details.sortOrder(),
                    details.openInNewTab());
        }

        @Test
        void should_discover_auto_icons_from_app_page_with_dashboard_icon_named_after_app() {
            // given
            var app = App.create(details("Home Assistant"), IconMode.AUTO, null);

            // when
            var source = app.iconSource();

            // then
            assertThat(source)
                    .contains(
                            new IconSource.AppPage(new AppUrl("https://home-assistant.example.com"), "home-assistant"));
        }

        @Test
        void should_map_other_modes_to_their_source_and_uploads_to_none() {
            // given
            var dashboard = App.create(details("Jellyfin"), IconMode.DASHBOARD_ICON, "jellyfin");
            var url = App.create(details("Jellyfin"), IconMode.URL, "https://cdn.example.com/jellyfin.png");
            var uploaded = new App(AppId.generate(), details("Jellyfin"), AppIcon.uploaded(ImageId.generate(), NOW));

            // when / then
            assertThat(dashboard.iconSource()).contains(new IconSource.DashboardIcon("jellyfin"));
            assertThat(url.iconSource()).contains(new IconSource.ImageUrl("https://cdn.example.com/jellyfin.png"));
            assertThat(uploaded.iconSource()).isEmpty();
        }

        @Test
        void should_derive_dashboard_icon_names_from_app_names() {
            assertThat(App.dashboardIconNameFor("Home Assistant")).contains("home-assistant");
            assertThat(App.dashboardIconNameFor("  qBittorrent  ")).contains("qbittorrent");
            assertThat(App.dashboardIconNameFor("Pi-hole (DNS)")).contains("pi-hole-dns");
            assertThat(App.dashboardIconNameFor("Médiathèque")).contains("mediatheque");
            assertThat(App.dashboardIconNameFor("a".repeat(99) + " b")).contains("a".repeat(99));
            assertThat(App.dashboardIconNameFor("日本")).isEmpty();
        }

        @Test
        void should_report_source_change_when_url_of_auto_icon_changes() {
            // given
            var app = App.create(details("Sonarr"), IconMode.AUTO, null);
            var dashboard = App.create(details("Radarr"), IconMode.DASHBOARD_ICON, "radarr");

            // when
            var autoChanged = app.update(withUrl(details("Sonarr"), "http://sonarr:8989"), IconMode.AUTO, null);
            var dashboardChanged = dashboard.update(
                    withUrl(details("Radarr"), "http://radarr:7878"), IconMode.DASHBOARD_ICON, "radarr");

            // then
            assertThat(autoChanged).isTrue();
            assertThat(dashboardChanged).isFalse();
        }

        @Test
        void should_use_fetched_icon_and_return_previous_image() {
            // given
            var previous = ImageId.generate();
            var fetched = ImageId.generate();
            var app = new App(
                    AppId.generate(),
                    details("Jellyfin"),
                    new AppIcon(IconMode.DASHBOARD_ICON, "jellyfin", previous, NOW));
            var later = NOW.plusSeconds(60);

            // when
            var replaced = app.useFetchedIcon(new IconSource.DashboardIcon("jellyfin"), fetched, later);

            // then
            assertThat(replaced).contains(previous);
            assertThat(app.icon()).isEqualTo(new AppIcon(IconMode.DASHBOARD_ICON, "jellyfin", fetched, later));
        }

        @Test
        void should_reject_fetched_icon_when_source_changed_meanwhile() {
            // given
            var app = App.create(details("Jellyfin"), IconMode.AUTO, null);
            var requestedSource = app.iconSource().orElseThrow();
            app.update(details("Jellyfin"), IconMode.DASHBOARD_ICON, "jellyfin");

            // when / then
            assertThat(app.isIconSource(requestedSource)).isFalse();
            assertThat(app.isIconSource(new IconSource.DashboardIcon("jellyfin")))
                    .isTrue();
            assertThat(app.isIconSource(new IconSource.DashboardIcon("jellyseerr")))
                    .isFalse();
            assertThatThrownBy(() -> app.useFetchedIcon(requestedSource, ImageId.generate(), NOW))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(app.icon().imageId()).isNull();
        }

        @Test
        void should_keep_auto_source_when_only_app_name_changes() {
            // given
            var app = App.create(details("Jellyfin"), IconMode.AUTO, null);
            var requestedSource = app.iconSource().orElseThrow();

            // when
            app.update(withUrl(details("Jellyfin Media"), "https://jellyfin.example.com"), IconMode.AUTO, null);

            // then
            assertThat(app.isIconSource(requestedSource)).isTrue();
        }
    }
}
