package io.github.katarem.remhome.home.infrastructure.rest;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.media.infrastructure.rest.ImageUrls;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An app tile of the home. Deliberately without the required groups: users only learn which apps they can open.
 *
 * @param iconUrl relative URL of the icon; {@code null} when there is none (the UI shows the initial)
 */
record HomeAppResponse(
        UUID id,
        String name,
        String url,
        String description,
        boolean openInNewTab,
        @Nullable String iconUrl) {

    static HomeAppResponse of(App app) {
        var details = app.details();
        return new HomeAppResponse(
                app.id().value(),
                details.name(),
                details.url().value(),
                details.description(),
                details.openInNewTab(),
                ImageUrls.of(app.icon().imageId()));
    }
}
