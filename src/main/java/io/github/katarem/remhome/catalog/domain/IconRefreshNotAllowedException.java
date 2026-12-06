package io.github.katarem.remhome.catalog.domain;

/** Uploaded icons have no source to obtain them again from. */
public class IconRefreshNotAllowedException extends RuntimeException {

    public IconRefreshNotAllowedException(AppId id) {
        super("The icon of app " + id + " was uploaded: upload a new image or choose another icon source");
    }
}
