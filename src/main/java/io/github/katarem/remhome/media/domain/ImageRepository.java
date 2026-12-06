package io.github.katarem.remhome.media.domain;

import java.util.Optional;

public interface ImageRepository {

    Image save(Image image);

    Optional<Image> findById(ImageId id);

    /** Deletes the image if it exists; references to it are cleared by the database. */
    void delete(ImageId id);
}
