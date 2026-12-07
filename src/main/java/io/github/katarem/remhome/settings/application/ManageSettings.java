package io.github.katarem.remhome.settings.application;

import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageRepository;
import io.github.katarem.remhome.settings.domain.Settings;
import io.github.katarem.remhome.settings.domain.SettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administration of the instance settings: welcome message, wallpaper and favicon. Replaced or removed wallpapers and
 * favicons are deleted. Every change locks the settings first, so concurrent changes never overwrite each other.
 */
@Service
public class ManageSettings {

    private final SettingsRepository settings;
    private final ImageRepository images;

    public ManageSettings(SettingsRepository settings, ImageRepository images) {
        this.settings = settings;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public Settings get() {
        return settings.get();
    }

    @Transactional
    public Settings updateWelcomeMessage(String welcomeMessage) {
        return settings.save(settings.getForUpdate().withWelcomeMessage(welcomeMessage));
    }

    /**
     * @throws io.github.katarem.remhome.media.domain.ImageTooLargeException above {@link Image#MAX_WALLPAPER_BYTES}
     * @throws io.github.katarem.remhome.media.domain.InvalidImageException when it is not a supported image
     */
    @Transactional
    public Settings setWallpaper(byte[] content) {
        var wallpaper = Image.create(content, Image.MAX_WALLPAPER_BYTES);
        var current = settings.getForUpdate();
        var image = images.save(wallpaper);
        var saved = settings.save(current.withWallpaper(image.id()));
        current.wallpaperId().ifPresent(images::delete);
        return saved;
    }

    @Transactional
    public void removeWallpaper() {
        var current = settings.getForUpdate();
        settings.save(current.withoutWallpaper());
        current.wallpaperId().ifPresent(images::delete);
    }

    /**
     * @throws io.github.katarem.remhome.media.domain.ImageTooLargeException above {@link Image#MAX_ICON_BYTES}
     * @throws io.github.katarem.remhome.media.domain.InvalidImageException when it is not a supported image
     */
    @Transactional
    public Settings setFavicon(byte[] content) {
        var favicon = Image.create(content, Image.MAX_ICON_BYTES);
        var current = settings.getForUpdate();
        var image = images.save(favicon);
        var saved = settings.save(current.withFavicon(image.id()));
        current.faviconId().ifPresent(images::delete);
        return saved;
    }

    @Transactional
    public void removeFavicon() {
        var current = settings.getForUpdate();
        settings.save(current.withoutFavicon());
        current.faviconId().ifPresent(images::delete);
    }
}
