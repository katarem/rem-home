package io.github.katarem.remhome.settings.infrastructure.rest;

import io.github.katarem.remhome.media.infrastructure.rest.ImageUrls;
import io.github.katarem.remhome.settings.domain.Settings;
import org.jspecify.annotations.Nullable;

/** @param wallpaperUrl relative URL of the wallpaper; {@code null} when there is none */
record SettingsResponse(String welcomeMessage, @Nullable String wallpaperUrl) {

    static SettingsResponse of(Settings settings) {
        return new SettingsResponse(settings.welcomeMessage(), ImageUrls.of(settings.wallpaper()));
    }
}
