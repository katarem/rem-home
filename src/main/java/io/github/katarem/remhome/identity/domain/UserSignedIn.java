package io.github.katarem.remhome.identity.domain;

import org.jspecify.annotations.Nullable;

/**
 * A user signed in through the identity provider.
 *
 * @param pictureUrl the picture URL the provider sent for the user, or {@code null} when it sent none (or an invalid
 *     one)
 */
public record UserSignedIn(String username, @Nullable String pictureUrl) {}
