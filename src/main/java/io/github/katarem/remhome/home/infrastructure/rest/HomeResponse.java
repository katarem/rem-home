package io.github.katarem.remhome.home.infrastructure.rest;

import io.github.katarem.remhome.home.application.HomeView;
import io.github.katarem.remhome.media.infrastructure.rest.ImageUrls;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * @param welcomeMessage empty when the administrator has not set one (the UI shows its localized default)
 * @param apps only the apps the user may open, by sort order and name
 */
record HomeResponse(String welcomeMessage, @Nullable String wallpaperUrl, List<HomeAppResponse> apps) {

    static HomeResponse of(HomeView home) {
        return new HomeResponse(
                home.settings().welcomeMessage(),
                ImageUrls.of(home.settings().wallpaper()),
                home.apps().stream().map(HomeAppResponse::of).toList());
    }
}
