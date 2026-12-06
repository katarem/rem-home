package io.github.katarem.remhome.catalog.domain;

import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.shared.domain.InvalidValueException;
import java.time.Instant;
import java.util.Objects;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The icon of an app: its source ({@code mode} and {@code ref}) and the cached image, if any.
 *
 * @param ref the dashboard-icons name ({@link IconMode#DASHBOARD_ICON}) or the image URL ({@link IconMode#URL});
 *     {@code null} for the other modes
 * @param imageId the stored image, {@code null} while none has been fetched or uploaded
 * @param updatedAt when the image last changed, {@code null} while there is none
 */
public record AppIcon(
        IconMode mode,
        @Nullable String ref,
        @Nullable ImageId imageId,
        @Nullable Instant updatedAt) {

    public static final Pattern DASHBOARD_ICON_NAME = Pattern.compile("^[a-z0-9-]{1,100}$");

    public AppIcon {
        Objects.requireNonNull(mode, "icon mode must not be null");
        switch (mode) {
            case DASHBOARD_ICON -> {
                if (ref == null || !DASHBOARD_ICON_NAME.matcher(ref).matches()) {
                    throw new InvalidValueException(
                            "iconRef", "must be a dashboard-icons name (lowercase letters, digits and dashes)");
                }
            }
            case URL -> {
                if (!AppUrl.isValid(ref)) {
                    throw new InvalidValueException("iconRef", "must be an absolute http(s) image URL");
                }
            }
            case AUTO, UPLOAD -> {
                if (ref != null) {
                    throw new IllegalArgumentException("icon mode " + mode + " has no reference");
                }
            }
        }
        if (mode == IconMode.UPLOAD && imageId == null) {
            throw new InvalidValueException("iconMode", "UPLOAD needs an uploaded icon: upload an image first");
        }
        if ((imageId == null) != (updatedAt == null)) {
            throw new IllegalArgumentException("the icon image and its update time go together");
        }
    }

    /** A new icon source without image yet; {@code ref} is ignored for the modes that do not use it. */
    public static AppIcon fromSource(IconMode mode, @Nullable String ref) {
        return new AppIcon(mode, usesRef(mode) ? ref : null, null, null);
    }

    public static AppIcon uploaded(ImageId imageId, Instant updatedAt) {
        return new AppIcon(IconMode.UPLOAD, null, imageId, updatedAt);
    }

    /** The same source with a new cached image. */
    public AppIcon withImage(ImageId newImageId, Instant newUpdatedAt) {
        return new AppIcon(mode, ref, newImageId, newUpdatedAt);
    }

    /** Whether this icon is obtained from {@code otherMode}/{@code otherRef}. */
    public boolean hasSource(IconMode otherMode, @Nullable String otherRef) {
        return mode == otherMode && Objects.equals(ref, usesRef(otherMode) ? otherRef : null);
    }

    private static boolean usesRef(IconMode mode) {
        return mode == IconMode.DASHBOARD_ICON || mode == IconMode.URL;
    }
}
