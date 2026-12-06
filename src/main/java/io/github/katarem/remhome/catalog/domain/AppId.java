package io.github.katarem.remhome.catalog.domain;

import io.github.katarem.remhome.shared.domain.UuidV7;
import java.util.Objects;
import java.util.UUID;

public record AppId(UUID value) {

    public AppId {
        Objects.requireNonNull(value, "app id must not be null");
    }

    public static AppId generate() {
        return new AppId(UuidV7.generate());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
