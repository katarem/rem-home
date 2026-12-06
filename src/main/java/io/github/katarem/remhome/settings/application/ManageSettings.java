package io.github.katarem.remhome.settings.application;

import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageRepository;
import io.github.katarem.remhome.settings.domain.Settings;
import io.github.katarem.remhome.settings.domain.SettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Administration of the home settings: welcome message and wallpaper. Replaced wallpapers are deleted. */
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
        return settings.save(settings.get().withWelcomeMessage(welcomeMessage));
    }

    /**
     * @throws io.github.katarem.remhome.media.domain.ImageTooLargeException above {@link Image#MAX_WALLPAPER_BYTES}
     * @throws io.github.katarem.remhome.media.domain.InvalidImageException when it is not a supported image
     */
    @Transactional
    public Settings setWallpaper(byte[] content) {
        var image = images.save(Image.create(content, Image.MAX_WALLPAPER_BYTES));
        var current = settings.get();
        var saved = settings.save(current.withWallpaper(image.id()));
        current.wallpaperId().ifPresent(images::delete);
        return saved;
    }

    @Transactional
    public void removeWallpaper() {
        var current = settings.get();
        settings.save(current.withoutWallpaper());
        current.wallpaperId().ifPresent(images::delete);
    }
}
