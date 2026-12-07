package io.github.katarem.remhome.identity.infrastructure.avatar;

import io.github.katarem.remhome.identity.application.RefreshUserAvatar;
import io.github.katarem.remhome.identity.domain.UserSignedIn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Async;

/**
 * Refreshes the avatar in the background after each OIDC sign-in, so the login never waits for (or fails because of)
 * the picture. A plain event listener: the sign-in runs outside any transaction.
 */
class UserAvatarRefreshListener {

    private static final Logger log = LoggerFactory.getLogger(UserAvatarRefreshListener.class);

    private final RefreshUserAvatar refreshUserAvatar;

    UserAvatarRefreshListener(RefreshUserAvatar refreshUserAvatar) {
        this.refreshUserAvatar = refreshUserAvatar;
    }

    @Async
    @EventListener
    void onUserSignedIn(UserSignedIn event) {
        try {
            refreshUserAvatar.refresh(event.username(), event.pictureUrl());
        } catch (DataIntegrityViolationException concurrentFirstAvatar) {
            // Two sign-ins stored the first avatar of the user at once: the other one won, nothing to do.
            log.debug("Avatar of user {} stored by a concurrent sign-in", event.username());
        }
    }
}
