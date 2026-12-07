package io.github.katarem.remhome.identity.domain;

import io.github.katarem.remhome.media.domain.ImageId;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The picture of a user, published by the identity provider as a URL (the OIDC {@code picture} claim) and stored by
 * rem-home as an image, so the browser never loads it from another origin. A user has at most one avatar.
 *
 * @param username the user it belongs to
 * @param imageId the stored picture
 * @param sourceUrl the picture URL it was downloaded from
 * @param fetchedAt when it was last downloaded
 */
public record UserAvatar(String username, ImageId imageId, String sourceUrl, Instant fetchedAt) {

    public static final int MAX_SOURCE_URL_LENGTH = 2048;

    public UserAvatar {
        Objects.requireNonNull(username, "username must not be null");
        if (username.isBlank()) {
            throw new IllegalArgumentException("username must not be blank");
        }
        Objects.requireNonNull(imageId, "image id must not be null");
        if (!isValidSourceUrl(sourceUrl)) {
            throw new IllegalArgumentException("source URL must be an absolute http(s) URL without user info");
        }
        Objects.requireNonNull(fetchedAt, "fetched at must not be null");
    }

    /**
     * Whether {@code url} can be the source of an avatar: an absolute {@code http} or {@code https} URL (lower-case
     * scheme) with a host, without user info, of at most {@value #MAX_SOURCE_URL_LENGTH} characters.
     */
    public static boolean isValidSourceUrl(@Nullable String url) {
        if (url == null || url.length() > MAX_SOURCE_URL_LENGTH) {
            return false;
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException invalidUrl) {
            return false;
        }
        return ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                && uri.getHost() != null
                && uri.getRawUserInfo() == null;
    }

    /**
     * What a sign-in with {@code pictureUrl} requires: removing the avatar when the provider no longer sends a valid
     * picture, downloading it when it is new, changed or older than {@code maxAge}, and nothing otherwise.
     *
     * @param current the stored avatar of the user, if any
     * @param pictureUrl the picture URL sent by the provider, if any
     */
    public static Refresh refreshFor(
            @Nullable UserAvatar current, @Nullable String pictureUrl, Instant now, Duration maxAge) {
        if (!isValidSourceUrl(pictureUrl)) {
            return current == null ? Refresh.KEEP : Refresh.REMOVE;
        }
        if (current == null || !current.isFrom(pictureUrl) || current.isStale(now, maxAge)) {
            return Refresh.FETCH;
        }
        return Refresh.KEEP;
    }

    public boolean isFrom(String url) {
        return sourceUrl.equals(url);
    }

    public boolean wasFetchedAfter(Instant instant) {
        return fetchedAt.isAfter(instant);
    }

    /** The same picture, downloaded again at {@code instant} with identical content. */
    public UserAvatar fetchedAgainAt(Instant instant) {
        return new UserAvatar(username, imageId, sourceUrl, instant);
    }

    private boolean isStale(Instant now, Duration maxAge) {
        return !now.isBefore(fetchedAt.plus(maxAge));
    }

    /** The outcome of {@link #refreshFor}. */
    public enum Refresh {
        /** Nothing to change: no network request. */
        KEEP,
        /** Download the picture and store it if it can be obtained. */
        FETCH,
        /** Delete the avatar and its image. */
        REMOVE
    }
}
