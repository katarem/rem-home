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
 */
public record Settings(String welcomeMessage, @Nullable ImageId wallpaper) {

    public static final int MAX_WELCOME_MESSAGE_LENGTH = 500;

    public Settings {
        welcomeMessage = welcomeMessage == null ? "" : welcomeMessage.strip();
        if (welcomeMessage.length() > MAX_WELCOME_MESSAGE_LENGTH) {
            throw new InvalidValueException(
                    "welcomeMessage", "must have at most " + MAX_WELCOME_MESSAGE_LENGTH + " characters");
        }
    }

    public static Settings defaults() {
        return new Settings("", null);
    }

    public Settings withWelcomeMessage(String newWelcomeMessage) {
        return new Settings(newWelcomeMessage, wallpaper);
    }

    public Settings withWallpaper(@Nullable ImageId newWallpaper) {
        return new Settings(welcomeMessage, newWallpaper);
    }

    public Optional<ImageId> wallpaperId() {
        return Optional.ofNullable(wallpaper);
    }

    public Settings withoutWallpaper() {
        return withWallpaper(null);
    }
}
