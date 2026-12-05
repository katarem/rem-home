package io.github.katarem.remhome.identity.infrastructure.rest;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.GroupName;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The authenticated user as seen by the SPA.
 *
 * @param admin whether the user belongs to the configured admin group
 * @param accountUrl where the user manages their account at the identity provider, if configured
 */
record MeResponse(
        String username,
        String displayName,
        @Nullable String email,
        List<String> groups,
        boolean admin,
        @Nullable String accountUrl) {

    static MeResponse of(CurrentUser user, boolean admin, String accountUrl) {
        return new MeResponse(
                user.username(),
                user.displayName(),
                user.email().isEmpty() ? null : user.email(),
                user.groups().stream().map(GroupName::value).toList(),
                admin,
                accountUrl.isEmpty() ? null : accountUrl);
    }
}
