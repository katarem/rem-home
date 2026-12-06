package io.github.katarem.remhome.catalog.application;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.catalog.domain.AppId;
import io.github.katarem.remhome.catalog.domain.AppRepository;
import io.github.katarem.remhome.catalog.domain.IconSource;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Obtains the icon of an app from its source and stores it, replacing (and deleting) the previous image.
 *
 * <p>Not transactional as a whole: the download can take seconds and must not hold a database connection or lock.
 * The result is only stored if the app still exists and still has the same icon source; otherwise it is discarded,
 * because a newer request is on its way. When no image can be obtained the current one is kept, so a temporarily
 * unreachable app never loses a working icon.
 */
@Service
public class RefreshAppIcon {

    private static final Logger log = LoggerFactory.getLogger(RefreshAppIcon.class);

    private final AppRepository apps;
    private final ImageRepository images;
    private final IconFetcher iconFetcher;
    private final TransactionOperations transactions;

    public RefreshAppIcon(
            AppRepository apps, ImageRepository images, IconFetcher iconFetcher, TransactionOperations transactions) {
        this.apps = apps;
        this.images = images;
        this.iconFetcher = iconFetcher;
        this.transactions = transactions;
    }

    public void refresh(AppId id) {
        var source = transactions.execute(status -> apps.findById(id).flatMap(App::iconSource));
        if (source == null || source.isEmpty()) {
            log.debug("Icon of app {} not refreshed: the app no longer exists or its icon was uploaded", id);
            return;
        }
        var image = fetch(source.get());
        if (image.isEmpty()) {
            log.info(
                    "No icon could be obtained for app {} from its {} source; keeping the current one",
                    id,
                    kindOf(source.get()));
            return;
        }
        transactions.executeWithoutResult(status -> store(id, source.get(), image.get()));
    }

    private Optional<Image> fetch(IconSource source) {
        return switch (source) {
            case IconSource.AppPage page ->
                iconFetcher
                        .fromAppPage(page.appUrl())
                        .or(() -> Optional.ofNullable(page.fallbackIconName()).flatMap(iconFetcher::dashboardIcon));
            case IconSource.DashboardIcon dashboardIcon -> iconFetcher.dashboardIcon(dashboardIcon.name());
            case IconSource.ImageUrl imageUrl -> iconFetcher.fromUrl(imageUrl.url());
        };
    }

    private void store(AppId id, IconSource source, Image image) {
        var app = apps.findByIdForUpdate(id);
        if (app.isEmpty() || !app.get().isIconSource(source)) {
            log.debug("Fetched icon of app {} discarded: the app was deleted or its icon source changed", id);
            return;
        }
        images.save(image);
        var previousImage = app.get().useFetchedIcon(source, image.id(), Instant.now());
        apps.save(app.get());
        previousImage.ifPresent(images::delete);
    }

    private static String kindOf(IconSource source) {
        return switch (source) {
            case IconSource.AppPage page -> "app page";
            case IconSource.DashboardIcon dashboardIcon -> "dashboard-icons";
            case IconSource.ImageUrl imageUrl -> "image URL";
        };
    }
}
