package io.github.katarem.remhome.media.domain;

import io.github.katarem.remhome.shared.domain.UuidV7;
import java.util.Objects;
import java.util.UUID;

public record ImageId(UUID value) {

    public ImageId {
        Objects.requireNonNull(value, "image id must not be null");
    }

    public static ImageId generate() {
        return new ImageId(UuidV7.generate());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
