package io.github.katarem.remhome.identity.domain;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * The authenticated person using rem-home, as asserted by the identity provider (OIDC claims or forward-auth headers).
 *
 * @param username stable login name, never blank
 * @param displayName human readable name; defaults to the username when the provider does not send one
 * @param email email address, or an empty string when the provider does not send one
 * @param groups groups the user belongs to, in the order the provider sent them (without duplicates)
 */
public record CurrentUser(String username, String displayName, String email, Set<GroupName> groups) {

    public CurrentUser {
        Objects.requireNonNull(username, "username must not be null");
        username = username.strip();
        if (username.isEmpty()) {
            throw new IllegalArgumentException("username must not be blank");
        }
        displayName = displayName == null || displayName.isBlank() ? username : displayName.strip();
        email = email == null ? "" : email.strip();
        groups = groups == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(groups));
    }

    public boolean isMemberOf(GroupName group) {
        return groups.contains(group);
    }
}
