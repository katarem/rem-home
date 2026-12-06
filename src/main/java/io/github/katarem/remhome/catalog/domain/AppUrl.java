package io.github.katarem.remhome.catalog.domain;

import io.github.katarem.remhome.shared.domain.InvalidValueException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;

/** Absolute {@code http} or {@code https} URL of at most 2048 characters. */
public record AppUrl(String value) {

    public static final int MAX_LENGTH = 2048;

    public AppUrl {
        Objects.requireNonNull(value, "url must not be null");
        if (!isValid(value)) {
            throw new InvalidValueException(
                    "url", "must be an absolute http(s) URL of at most " + MAX_LENGTH + " characters");
        }
    }

    /** Tells whether {@code value} is a valid app URL, without throwing. */
    public static boolean isValid(String value) {
        if (value == null
                || value.length() > MAX_LENGTH
                || !(value.startsWith("http://") || value.startsWith("https://"))) {
            return false;
        }
        try {
            // The authority (not the host) is checked: homelab host names such as "my_app" are not RFC 2396 hosts.
            var authority = new URI(value).getRawAuthority();
            return authority != null && !authority.isBlank();
        } catch (URISyntaxException exception) {
            return false;
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
