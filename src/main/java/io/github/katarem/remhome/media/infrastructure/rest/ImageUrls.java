package io.github.katarem.remhome.media.infrastructure.rest;

import io.github.katarem.remhome.media.domain.ImageId;
import org.jspecify.annotations.Nullable;

/**
 * URLs of stored images as returned by the API: relative and without a leading slash ({@code api/images/<id>}), so the
 * SPA resolves them against its {@code <base href>} and they also work when rem-home runs under a sub-path.
 */
public final class ImageUrls {

    private ImageUrls() {}

    public static @Nullable String of(@Nullable ImageId id) {
        return id == null ? null : "api/images/" + id.value();
    }
}
