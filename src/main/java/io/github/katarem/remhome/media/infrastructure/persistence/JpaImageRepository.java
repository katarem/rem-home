package io.github.katarem.remhome.media.infrastructure.persistence;

import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageContentType;
import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaImageRepository implements ImageRepository {

    private final SpringDataImageRepository images;

    JpaImageRepository(SpringDataImageRepository images) {
        this.images = images;
    }

    @Override
    public Image save(Image image) {
        images.save(new ImageEntity(
                image.id().value(), image.contentType().mediaType(), image.content(), image.sha256(), Instant.now()));
        return image;
    }

    @Override
    public Optional<Image> findById(ImageId id) {
        return images.findById(id.value()).map(JpaImageRepository::toDomain);
    }

    @Override
    public void delete(ImageId id) {
        images.deleteWithoutLoading(id.value());
    }

    private static Image toDomain(ImageEntity entity) {
        var contentType = ImageContentType.fromMediaType(entity.contentType())
                .orElseThrow(() -> new IllegalStateException(
                        "Unknown image content type in the database: " + entity.contentType()));
        return new Image(new ImageId(entity.getId()), contentType, entity.content(), entity.sha256());
    }
}
