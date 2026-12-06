package io.github.katarem.remhome.catalog.domain;

import java.util.Objects;

/** The icon of an app has to be obtained (again) from its source: the app was created, edited or refreshed. */
public record AppIconSourceChanged(AppId appId) {

    public AppIconSourceChanged {
        Objects.requireNonNull(appId, "app id must not be null");
    }
}
