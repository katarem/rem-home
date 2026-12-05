package io.github.katarem.remhome.identity.domain;

import java.util.Objects;
import java.util.Optional;

/**
 * Name of a group of the identity provider (for example {@code jellyfin_user}). Group names are compared exactly and are
 * case-sensitive. They cannot contain commas or whitespace because those are the separators used to transport them.
 */
public record GroupName(String value) {

    public static final int MAX_LENGTH = 200;

    public GroupName {
        Objects.requireNonNull(value, "group name must not be null");
        validationError(value).ifPresent(error -> {
            throw new IllegalArgumentException(error);
        });
    }

    /** Tells whether {@code value} is a valid group name, without throwing. */
    public static boolean isValid(String value) {
        return value != null && validationError(value).isEmpty();
    }

    private static Optional<String> validationError(String value) {
        if (value.isEmpty()) {
            return Optional.of("group name must not be empty");
        }
        if (value.length() > MAX_LENGTH) {
            return Optional.of("group name must be at most " + MAX_LENGTH + " characters");
        }
        if (value.chars().anyMatch(character -> character == ',' || Character.isWhitespace(character))) {
            return Optional.of("group name must not contain commas or whitespace");
        }
        return Optional.empty();
    }

    @Override
    public String toString() {
        return value;
    }
}
