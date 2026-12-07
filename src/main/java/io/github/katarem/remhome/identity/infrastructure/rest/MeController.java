package io.github.katarem.remhome.identity.infrastructure.rest;

import io.github.katarem.remhome.identity.application.GetUserAvatar;
import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.GroupName;
import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties.AuthMode;
import io.github.katarem.remhome.identity.infrastructure.security.AuthenticatedUser;
import io.github.katarem.remhome.media.domain.ImageId;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
class MeController {

    private final GroupName adminGroup;
    private final String accountUrl;
    private final boolean avatarsEnabled;
    private final GetUserAvatar getUserAvatar;

    MeController(RemHomeProperties properties, GetUserAvatar getUserAvatar) {
        this.adminGroup = properties.adminGroupName();
        this.accountUrl = properties.accountUrl();
        // Avatars come from the OIDC "picture" claim; rows left by a former OIDC configuration are ignored.
        this.avatarsEnabled = properties.auth().mode() == AuthMode.OIDC;
        this.getUserAvatar = getUserAvatar;
    }

    @GetMapping
    MeResponse me(@AuthenticatedUser CurrentUser user) {
        return MeResponse.of(user, user.isMemberOf(adminGroup), accountUrl, avatarOf(user));
    }

    private @Nullable ImageId avatarOf(CurrentUser user) {
        return avatarsEnabled ? getUserAvatar.imageIdOf(user.username()).orElse(null) : null;
    }
}
