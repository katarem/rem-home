package io.github.katarem.remhome.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.catalog.domain.AppDetails;
import io.github.katarem.remhome.catalog.domain.AppIcon;
import io.github.katarem.remhome.catalog.domain.AppId;
import io.github.katarem.remhome.catalog.domain.AppRepository;
import io.github.katarem.remhome.catalog.domain.AppUrl;
import io.github.katarem.remhome.catalog.domain.IconMode;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

class RefreshAppIconTest {

    private static final byte[] PNG = Base64.getDecoder()
            .decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");
    private static final Instant BEFORE = Instant.parse("2026-12-01T10:00:00Z");

    private final InMemoryApps apps = new InMemoryApps();
    private final InMemoryImages images = new InMemoryImages();
    private final StubIconFetcher fetcher = new StubIconFetcher();
    private final RefreshAppIcon refreshAppIcon =
            new RefreshAppIcon(apps, images, fetcher, TransactionOperations.withoutTransaction());

    private static AppDetails details(String name) {
        return new AppDetails(name, new AppUrl("http://sonarr:8989"), "", Set.of(), 0, false);
    }

    private static Image png() {
        return Image.create(PNG, Image.MAX_ICON_BYTES);
    }

    private App existingApp(AppIcon icon) {
        var app = new App(AppId.generate(), details("Home Assistant"), icon);
        apps.save(app);
        return app;
    }

    private ImageId storedImage() {
        return images.save(png()).id();
    }

    @Test
    void should_store_icon_from_app_page_and_delete_previous_image() {
        // given
        var previous = storedImage();
        var app = existingApp(AppIcon.fromSource(IconMode.AUTO, null).withImage(previous, BEFORE));
        var discovered = png();
        fetcher.appPage = Optional.of(discovered);

        // when
        refreshAppIcon.refresh(app.id());

        // then
        var icon = apps.findById(app.id()).orElseThrow().icon();
        assertThat(icon.imageId()).isEqualTo(discovered.id());
        assertThat(icon.updatedAt()).isAfter(BEFORE);
        assertThat(images.stored.keySet()).containsExactly(discovered.id());
        assertThat(fetcher.requests).containsExactly("page http://sonarr:8989");
    }

    @Test
    void should_fall_back_to_dashboard_icon_named_after_app_when_page_has_no_icon() {
        // given
        var app = existingApp(AppIcon.fromSource(IconMode.AUTO, null));
        var dashboardIcon = png();
        fetcher.dashboardIcon = Optional.of(dashboardIcon);

        // when
        refreshAppIcon.refresh(app.id());

        // then
        assertThat(fetcher.requests).containsExactly("page http://sonarr:8989", "dashboard home-assistant");
        assertThat(apps.findById(app.id()).orElseThrow().icon().imageId()).isEqualTo(dashboardIcon.id());
    }

    @Test
    void should_fetch_dashboard_icon_and_url_sources_directly() {
        // given
        var dashboard = existingApp(AppIcon.fromSource(IconMode.DASHBOARD_ICON, "sonarr"));
        var url = existingApp(AppIcon.fromSource(IconMode.URL, "https://cdn.example.com/sonarr.png"));
        fetcher.dashboardIcon = Optional.of(png());
        fetcher.url = Optional.of(png());

        // when
        refreshAppIcon.refresh(dashboard.id());
        refreshAppIcon.refresh(url.id());

        // then
        assertThat(fetcher.requests).containsExactly("dashboard sonarr", "url https://cdn.example.com/sonarr.png");
        assertThat(images.stored).hasSize(2);
    }

    @Test
    void should_keep_current_icon_when_no_image_can_be_obtained() {
        // given
        var previous = storedImage();
        var app = existingApp(AppIcon.fromSource(IconMode.AUTO, null).withImage(previous, BEFORE));

        // when
        refreshAppIcon.refresh(app.id());

        // then
        assertThat(apps.findById(app.id()).orElseThrow().icon())
                .isEqualTo(AppIcon.fromSource(IconMode.AUTO, null).withImage(previous, BEFORE));
        assertThat(images.stored.keySet()).containsExactly(previous);
    }

    @Test
    void should_discard_fetched_image_when_icon_source_changed_during_download() {
        // given
        var app = existingApp(AppIcon.fromSource(IconMode.AUTO, null));
        fetcher.appPage = Optional.of(png());
        fetcher.duringFetch = () -> {
            var changed = apps.findById(app.id()).orElseThrow();
            changed.update(changed.details(), IconMode.DASHBOARD_ICON, "sonarr");
            apps.save(changed);
        };

        // when
        refreshAppIcon.refresh(app.id());

        // then
        assertThat(apps.findById(app.id()).orElseThrow().icon())
                .isEqualTo(AppIcon.fromSource(IconMode.DASHBOARD_ICON, "sonarr"));
        assertThat(images.stored).isEmpty();
    }

    @Test
    void should_discard_fetched_image_when_app_was_deleted_during_download() {
        // given
        var app = existingApp(AppIcon.fromSource(IconMode.AUTO, null));
        fetcher.appPage = Optional.of(png());
        fetcher.duringFetch = () -> apps.delete(app.id());

        // when
        refreshAppIcon.refresh(app.id());

        // then
        assertThat(apps.findById(app.id())).isEmpty();
        assertThat(images.stored).isEmpty();
    }

    @Test
    void should_not_fetch_anything_for_uploaded_icons_or_missing_apps() {
        // given
        var uploaded = existingApp(AppIcon.uploaded(storedImage(), BEFORE));

        // when
        refreshAppIcon.refresh(uploaded.id());
        refreshAppIcon.refresh(AppId.generate());

        // then
        assertThat(fetcher.requests).isEmpty();
    }

    private static final class StubIconFetcher implements IconFetcher {

        Optional<Image> appPage = Optional.empty();
        Optional<Image> dashboardIcon = Optional.empty();
        Optional<Image> url = Optional.empty();
        Runnable duringFetch = () -> {};
        final List<String> requests = new ArrayList<>();

        @Override
        public Optional<Image> fromAppPage(AppUrl appUrl) {
            requests.add("page " + appUrl.value());
            duringFetch.run();
            return appPage;
        }

        @Override
        public Optional<Image> dashboardIcon(String name) {
            requests.add("dashboard " + name);
            return dashboardIcon;
        }

        @Override
        public Optional<Image> fromUrl(String imageUrl) {
            requests.add("url " + imageUrl);
            return url;
        }
    }

    private static final class InMemoryApps implements AppRepository {

        private final Map<AppId, App> apps = new HashMap<>();

        @Override
        public List<App> findAll() {
            return apps.values().stream().map(InMemoryApps::copy).toList();
        }

        @Override
        public Optional<App> findById(AppId id) {
            return Optional.ofNullable(apps.get(id)).map(InMemoryApps::copy);
        }

        @Override
        public Optional<App> findByIdForUpdate(AppId id) {
            return findById(id);
        }

        @Override
        public App save(App app) {
            apps.put(app.id(), copy(app));
            return copy(app);
        }

        @Override
        public void delete(AppId id) {
            apps.remove(id);
        }

        /** Like a database, callers never share the stored instance. */
        private static App copy(App app) {
            return new App(app.id(), app.details(), app.icon());
        }
    }

    private static final class InMemoryImages implements ImageRepository {

        final Map<ImageId, Image> stored = new HashMap<>();

        @Override
        public Image save(Image image) {
            stored.put(image.id(), image);
            return image;
        }

        @Override
        public Optional<Image> findById(ImageId id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public void delete(ImageId id) {
            stored.remove(id);
        }
    }
}
