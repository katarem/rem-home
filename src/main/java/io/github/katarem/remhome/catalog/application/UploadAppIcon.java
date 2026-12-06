package io.github.katarem.remhome.catalog.application;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.catalog.domain.AppId;
import io.github.katarem.remhome.catalog.domain.AppNotFoundException;
import io.github.katarem.remhome.catalog.domain.AppRepository;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Overrides the icon of an app with an uploaded image; the previous icon image is deleted. */
@Service
public class UploadAppIcon {

    private final AppRepository apps;
    private final ImageRepository images;

    public UploadAppIcon(AppRepository apps, ImageRepository images) {
        this.apps = apps;
        this.images = images;
    }

    /**
     * @throws io.github.katarem.remhome.media.domain.ImageTooLargeException above {@link Image#MAX_ICON_BYTES}
     * @throws io.github.katarem.remhome.media.domain.InvalidImageException when it is not a supported image
     */
    @Transactional
    public App upload(AppId id, byte[] content) {
        var app = apps.findByIdForUpdate(id).orElseThrow(() -> new AppNotFoundException(id));
        var image = images.save(Image.create(content, Image.MAX_ICON_BYTES));
        var previousImage = app.useUploadedIcon(image.id(), Instant.now());
        var saved = apps.save(app);
        previousImage.ifPresent(images::delete);
        return saved;
    }
}
