package io.github.katarem.remhome.identity.domain;

import io.github.katarem.remhome.media.domain.ImageId;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The picture of a user, read from the LDAP directory (a binary photo) or published by the identity provider as a URL
 * (the OIDC {@code picture} claim), and stored by rem-home as an image so the browser never loads it from another
 * origin. A user has at most one avatar.
 *
 * @param username the user it belongs to
 * @param imageId the stored picture
 * @param source where the picture comes from
 * @param sourceUrl the picture URL it was downloaded from; {@code null} for a directory photo
 * @param fetchedAt when it was last obtained
 */
public record UserAvatar(
        String username,
        ImageId imageId,
        Source source,
        @Nullable String sourceUrl,
        Instant fetchedAt) {

    public static final int MAX_SOURCE_URL_LENGTH = 2048;

    public UserAvatar {
        Objects.requireNonNull(username, "username must not be null");
        if (username.isBlank()) {
            throw new IllegalArgumentException("username must not be blank");
        }
        Objects.requireNonNull(imageId, "image id must not be null");
        Objects.requireNonNull(source, "source must not be null");
        switch (source) {
            case PICTURE_URL -> {
                if (!isValidSourceUrl(sourceUrl)) {
                    throw new IllegalArgumentException("source URL must be an absolute http(s) URL without user info");
                }
            }
            case DIRECTORY -> {
                if (sourceUrl != null) {
                    throw new IllegalArgumentException("a directory photo has no source URL");
                }
            }
        }
        Objects.requireNonNull(fetchedAt, "fetched at must not be null");
    }

    /** An avatar downloaded from the picture URL sent by the identity provider. */
    public static UserAvatar fromPicture(String username, ImageId imageId, String sourceUrl, Instant fetchedAt) {
        return new UserAvatar(username, imageId, Source.PICTURE_URL, sourceUrl, fetchedAt);
    }

    /** An avatar read from the photo of the user in the LDAP directory. */
    public static UserAvatar fromDirectory(String username, ImageId imageId, Instant fetchedAt) {
        return new UserAvatar(username, imageId, Source.DIRECTORY, null, fetchedAt);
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
     * picture, downloading it when it is new, changed or older than {@code maxAge}, and nothing otherwise. A directory
     * avatar is never from the picture URL: it is replaced by the picture, or removed when there is none.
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

    /** Whether it was downloaded from {@code url}; never true for a directory photo. */
    public boolean isFrom(String url) {
        return source == Source.PICTURE_URL && url.equals(sourceUrl);
    }

    public boolean isFromDirectory() {
        return source == Source.DIRECTORY;
    }

    public boolean wasFetchedAfter(Instant instant) {
        return fetchedAt.isAfter(instant);
    }

    /** The same picture, obtained again at {@code instant} with identical content. */
    public UserAvatar fetchedAgainAt(Instant instant) {
        return new UserAvatar(username, imageId, source, sourceUrl, instant);
    }

    private boolean isStale(Instant now, Duration maxAge) {
        return !now.isBefore(fetchedAt.plus(maxAge));
    }

    /** Where the picture of an avatar comes from. */
    public enum Source {
        /** The URL of the OIDC {@code picture} claim. */
        PICTURE_URL,
        /** The photo attribute of the user entry in the LDAP directory. */
        DIRECTORY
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
