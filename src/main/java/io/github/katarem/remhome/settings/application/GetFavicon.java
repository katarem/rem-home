package io.github.katarem.remhome.settings.application;

import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageRepository;
import io.github.katarem.remhome.settings.domain.SettingsRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The favicon configured by the admins, shown in the browser tab on every page of the SPA. */
@Service
public class GetFavicon {

    private final SettingsRepository settings;
    private final ImageRepository images;

    public GetFavicon(SettingsRepository settings, ImageRepository images) {
        this.settings = settings;
        this.images = images;
    }

    /** The current favicon image; empty when none is set. */
    @Transactional(readOnly = true)
    public Optional<Image> current() {
        return settings.get().faviconId().flatMap(images::findById);
    }
}
