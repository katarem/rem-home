package io.github.katarem.remhome.media.domain;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Objects;

/**
 * An immutable stored image (app icon, wallpaper, favicon or user avatar). Replacing an image always creates a new one
 * with a new id, so clients can cache images forever.
 *
 * @param sha256 hex SHA-256 of the content, used as HTTP entity tag
 */
public record Image(ImageId id, ImageContentType contentType, byte[] content, String sha256) {

    public static final long MAX_ICON_BYTES = 1024L * 1024;
    public static final long MAX_WALLPAPER_BYTES = 10L * 1024 * 1024;
    /** Avatars are shown at 40 px: 1 MB is ample for a profile picture. */
    public static final long MAX_AVATAR_BYTES = 1024L * 1024;

    public Image {
        Objects.requireNonNull(id, "image id must not be null");
        Objects.requireNonNull(contentType, "content type must not be null");
        Objects.requireNonNull(content, "content must not be null");
        Objects.requireNonNull(sha256, "sha256 must not be null");
        content = content.clone();
    }

    /**
     * Creates a new image after checking its size and detecting its format from the content.
     *
     * @throws ImageTooLargeException when the content is larger than {@code maxBytes}
     * @throws InvalidImageException when the content is empty or not a supported image
     */
    public static Image create(byte[] content, long maxBytes) {
        Objects.requireNonNull(content, "content must not be null");
        if (content.length > maxBytes) {
            throw new ImageTooLargeException(maxBytes);
        }
        var contentType = ImageContentType.detect(content).orElseThrow(InvalidImageException::new);
        return new Image(ImageId.generate(), contentType, content, sha256Of(content));
    }

    @Override
    public byte[] content() {
        return content.clone();
    }

    public int sizeBytes() {
        return content.length;
    }

    private static String sha256Of(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by every Java platform", exception);
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Image image
                && id.equals(image.id)
                && contentType == image.contentType
                && Arrays.equals(content, image.content)
                && sha256.equals(image.sha256);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, contentType, Arrays.hashCode(content), sha256);
    }

    @Override
    public String toString() {
        return "Image[id=" + id + ", contentType=" + contentType + ", sizeBytes=" + content.length + "]";
    }
}
