package io.github.katarem.remhome.identity.infrastructure.rest;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.GroupName;
import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.media.infrastructure.rest.ImageUrls;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The authenticated user as seen by the SPA.
 *
 * @param admin whether the user belongs to the configured admin group
 * @param accountUrl where the user manages their account at the identity provider, if configured
 * @param avatarUrl the user's picture stored by rem-home ({@code api/images/<id>}, relative), or {@code null} when
 *     there is none (always in header mode)
 */
record MeResponse(
        String username,
        String displayName,
        @Nullable String email,
        List<String> groups,
        boolean admin,
        @Nullable String accountUrl,
        @Nullable String avatarUrl) {

    static MeResponse of(CurrentUser user, boolean admin, String accountUrl, @Nullable ImageId avatar) {
        return new MeResponse(
                user.username(),
                user.displayName(),
                user.email().isEmpty() ? null : user.email(),
                user.groups().stream().map(GroupName::value).toList(),
                admin,
                accountUrl.isEmpty() ? null : accountUrl,
                ImageUrls.of(avatar));
    }
}
