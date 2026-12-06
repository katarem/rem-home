package io.github.katarem.remhome.catalog.domain;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.shared.domain.InvalidValueException;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** An application of the homelab shown as a tile on the home of the users allowed to see it. */
public final class App {

    private final AppId id;
    private AppDetails details;
    private AppIcon icon;

    public App(AppId id, AppDetails details, AppIcon icon) {
        this.id = Objects.requireNonNull(id, "app id must not be null");
        this.details = Objects.requireNonNull(details, "app details must not be null");
        this.icon = Objects.requireNonNull(icon, "app icon must not be null");
    }

    /** A new app whose icon will be obtained from the given source. */
    public static App create(AppDetails details, IconMode iconMode, @Nullable String iconRef) {
        return new App(AppId.generate(), details, AppIcon.fromSource(iconMode, iconRef));
    }

    /**
     * Visible to everybody when it requires no group, otherwise to the members of any of its groups (exact,
     * case-sensitive match).
     */
    public boolean isVisibleTo(CurrentUser user) {
        return details.requiredGroups().isEmpty()
                || details.requiredGroups().stream().anyMatch(user::isMemberOf);
    }

    /**
     * Replaces the details and the icon source. The current image is kept until a new one is obtained from the new
     * source. {@link IconMode#UPLOAD} keeps an already uploaded icon and is rejected otherwise.
     *
     * @return whether the icon source changed, so a new icon has to be obtained
     */
    public boolean update(AppDetails newDetails, IconMode iconMode, @Nullable String iconRef) {
        Objects.requireNonNull(newDetails, "app details must not be null");
        if (iconMode == IconMode.UPLOAD && icon.mode() != IconMode.UPLOAD) {
            throw new InvalidValueException("iconMode", "UPLOAD needs an uploaded icon: upload an image first");
        }
        details = newDetails;
        if (icon.hasSource(iconMode, iconRef)) {
            return false;
        }
        var newSource = AppIcon.fromSource(iconMode, iconRef);
        icon = icon.imageId() == null
                ? newSource
                : newSource.withImage(icon.imageId(), Objects.requireNonNull(icon.updatedAt()));
        return true;
    }

    /**
     * Uses an uploaded image as icon.
     *
     * @return the previous image, which is no longer referenced
     */
    public Optional<ImageId> useUploadedIcon(ImageId imageId, Instant uploadedAt) {
        var previous = Optional.ofNullable(icon.imageId());
        icon = AppIcon.uploaded(imageId, uploadedAt);
        return previous;
    }

    /** Whether the icon can be obtained again from its source (uploaded icons have no source to refresh from). */
    public boolean canRefreshIcon() {
        return icon.mode() != IconMode.UPLOAD;
    }

    public AppId id() {
        return id;
    }

    public AppDetails details() {
        return details;
    }

    public AppIcon icon() {
        return icon;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof App app && id.equals(app.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "App[id=" + id + ", name=" + details.name() + "]";
    }
}
