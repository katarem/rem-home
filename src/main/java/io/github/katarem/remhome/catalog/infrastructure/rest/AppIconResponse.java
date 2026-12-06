package io.github.katarem.remhome.catalog.infrastructure.rest;

import io.github.katarem.remhome.catalog.domain.AppIcon;
import io.github.katarem.remhome.catalog.domain.IconMode;
import io.github.katarem.remhome.media.infrastructure.rest.ImageUrls;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * @param ref dashboard-icons name or image URL; {@code null} for {@code AUTO} and {@code UPLOAD}
 * @param imageUrl relative URL of the stored icon; {@code null} while there is none
 */
record AppIconResponse(
        IconMode mode,
        @Nullable String ref,
        @Nullable String imageUrl,
        @Nullable Instant updatedAt) {

    static AppIconResponse of(AppIcon icon) {
        return new AppIconResponse(icon.mode(), icon.ref(), ImageUrls.of(icon.imageId()), icon.updatedAt());
    }
}
