package io.github.katarem.remhome.catalog.domain;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.shared.domain.InvalidValueException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** An application of the homelab shown as a tile on the home of the users allowed to see it. */
public final class App {

    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");
    private static final Pattern EDGE_DASHES = Pattern.compile("^-+|-+$");
    private static final int MAX_DASHBOARD_ICON_NAME_LENGTH = 100;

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
     * @return whether the icon source changed (including the URL of an app whose icon is discovered from its page), so
     *     a new icon has to be obtained
     */
    public boolean update(AppDetails newDetails, IconMode iconMode, @Nullable String iconRef) {
        Objects.requireNonNull(newDetails, "app details must not be null");
        if (iconMode == IconMode.UPLOAD && icon.mode() != IconMode.UPLOAD) {
            throw new InvalidValueException("iconMode", "UPLOAD needs an uploaded icon: upload an image first");
        }
        var pageChanged = iconMode == IconMode.AUTO && !details.url().equals(newDetails.url());
        details = newDetails;
        if (icon.hasSource(iconMode, iconRef) && !pageChanged) {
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

    /** Where the icon image is obtained from; empty for uploaded icons. */
    public Optional<IconSource> iconSource() {
        return switch (icon.mode()) {
            case AUTO ->
                Optional.of(new IconSource.AppPage(
                        details.url(), dashboardIconNameFor(details.name()).orElse(null)));
            case DASHBOARD_ICON -> Optional.of(new IconSource.DashboardIcon(Objects.requireNonNull(icon.ref())));
            case URL -> Optional.of(new IconSource.ImageUrl(Objects.requireNonNull(icon.ref())));
            case UPLOAD -> Optional.empty();
        };
    }

    /**
     * Whether an image obtained from {@code source} may still become the icon: false when the icon source changed (or
     * an icon was uploaded) after the image was requested.
     */
    public boolean isIconSource(IconSource source) {
        return switch (source) {
            case IconSource.AppPage page ->
                icon.mode() == IconMode.AUTO && details.url().equals(page.appUrl());
            case IconSource.DashboardIcon dashboardIcon ->
                icon.hasSource(IconMode.DASHBOARD_ICON, dashboardIcon.name());
            case IconSource.ImageUrl imageUrl -> icon.hasSource(IconMode.URL, imageUrl.url());
        };
    }

    /**
     * Uses an image obtained from the icon source.
     *
     * @return the previous image, which is no longer referenced
     * @throws IllegalStateException when {@code source} is no longer the icon source (see {@link #isIconSource})
     */
    public Optional<ImageId> useFetchedIcon(IconSource source, ImageId imageId, Instant fetchedAt) {
        if (!isIconSource(source)) {
            throw new IllegalStateException("the icon source of " + this + " changed while its icon was fetched");
        }
        var previous = Optional.ofNullable(icon.imageId());
        icon = icon.withImage(imageId, fetchedAt);
        return previous;
    }

    /**
     * The dashboard-icons name of an app, as the collection names them: lowercase ASCII words joined by dashes
     * ({@code "Home Assistant"} becomes {@code "home-assistant"}).
     */
    static Optional<String> dashboardIconNameFor(String appName) {
        var withoutAccents = Normalizer.normalize(appName, Normalizer.Form.NFKD).replaceAll("\\p{M}", "");
        var name = withoutDashesAtEdges(NON_ALPHANUMERIC
                .matcher(withoutAccents.toLowerCase(Locale.ROOT))
                .replaceAll("-"));
        if (name.length() > MAX_DASHBOARD_ICON_NAME_LENGTH) {
            name = withoutDashesAtEdges(name.substring(0, MAX_DASHBOARD_ICON_NAME_LENGTH));
        }
        return name.isEmpty() ? Optional.empty() : Optional.of(name);
    }

    private static String withoutDashesAtEdges(String name) {
        return EDGE_DASHES.matcher(name).replaceAll("");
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
