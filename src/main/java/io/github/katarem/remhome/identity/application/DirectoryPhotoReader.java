package io.github.katarem.remhome.identity.application;

/** Reads user photos from the LDAP directory. */
public interface DirectoryPhotoReader {

    /** Used when no directory is configured: no user has a directory photo. */
    DirectoryPhotoReader DISABLED = username -> DirectoryPhoto.MISSING;

    /**
     * The photo of {@code username} in the directory, validated as an image of at most
     * {@link io.github.katarem.remhome.media.domain.Image#MAX_AVATAR_BYTES}. Failures are never thrown: they are
     * reported as {@link DirectoryPhoto#UNAVAILABLE}.
     */
    DirectoryPhoto read(String username);
}
