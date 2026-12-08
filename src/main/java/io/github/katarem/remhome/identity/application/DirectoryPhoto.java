package io.github.katarem.remhome.identity.application;

import io.github.katarem.remhome.media.domain.Image;
import java.util.Objects;

/**
 * The result of reading the photo of a user from the LDAP directory: {@link Found} with the validated image,
 * {@link #MISSING} when the user has no usable photo, or {@link #UNAVAILABLE} when the directory could not tell.
 */
public sealed interface DirectoryPhoto permits DirectoryPhoto.Found, DirectoryPhoto.NoPhoto {

    /**
     * The user has no usable photo: not found in the directory, entry without the photo attribute, a value that is
     * not a supported image or is too large, or no directory configured. A statement about the user.
     */
    DirectoryPhoto MISSING = NoPhoto.MISSING;

    /**
     * The directory could not be read (unreachable, timeout, bind failure, several matching entries…). A problem of
     * the directory or its configuration, not a statement about the user.
     */
    DirectoryPhoto UNAVAILABLE = NoPhoto.UNAVAILABLE;

    static DirectoryPhoto found(Image image) {
        return new Found(image);
    }

    /**
     * @param image the photo, already validated (supported format detected from its bytes, within
     *     {@link Image#MAX_AVATAR_BYTES})
     */
    record Found(Image image) implements DirectoryPhoto {

        public Found {
            Objects.requireNonNull(image, "image must not be null");
        }
    }

    /** No photo to use; see {@link #MISSING} and {@link #UNAVAILABLE}. */
    enum NoPhoto implements DirectoryPhoto {
        MISSING,
        UNAVAILABLE
    }
}
