package io.github.katarem.remhome.settings.domain;

import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.shared.domain.InvalidValueException;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Instance-wide settings of the home page.
 *
 * @param welcomeMessage plain text shown above the apps ({@code {name}} is replaced by the user's name); empty means
 *     the localized default greeting
 * @param wallpaper background image, {@code null} for none
 * @param favicon icon shown in the browser tab on every page, {@code null} for none
 */
public record Settings(
        String welcomeMessage,
        @Nullable ImageId wallpaper,
        @Nullable ImageId favicon) {

    public static final int MAX_WELCOME_MESSAGE_LENGTH = 500;

    public Settings {
        welcomeMessage = welcomeMessage == null ? "" : welcomeMessage.strip();
        if (welcomeMessage.length() > MAX_WELCOME_MESSAGE_LENGTH) {
            throw new InvalidValueException(
                    "welcomeMessage", "must have at most " + MAX_WELCOME_MESSAGE_LENGTH + " characters");
        }
    }

    public static Settings defaults() {
        return new Settings("", null, null);
    }

    public Settings withWelcomeMessage(String newWelcomeMessage) {
        return new Settings(newWelcomeMessage, wallpaper, favicon);
    }

    public Settings withWallpaper(@Nullable ImageId newWallpaper) {
        return new Settings(welcomeMessage, newWallpaper, favicon);
    }

    public Optional<ImageId> wallpaperId() {
        return Optional.ofNullable(wallpaper);
    }

    public Settings withoutWallpaper() {
        return withWallpaper(null);
    }

    public Settings withFavicon(@Nullable ImageId newFavicon) {
        return new Settings(welcomeMessage, wallpaper, newFavicon);
    }

    public Optional<ImageId> faviconId() {
        return Optional.ofNullable(favicon);
    }

    public Settings withoutFavicon() {
        return withFavicon(null);
    }
}
