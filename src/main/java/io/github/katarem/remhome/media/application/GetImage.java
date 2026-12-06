package io.github.katarem.remhome.media.application;

import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetImage {

    private final ImageRepository images;

    public GetImage(ImageRepository images) {
        this.images = images;
    }

    @Transactional(readOnly = true)
    public Optional<Image> byId(ImageId id) {
        return images.findById(id);
    }
}
