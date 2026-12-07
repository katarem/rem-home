package io.github.katarem.remhome.identity.application;

import io.github.katarem.remhome.identity.domain.UserAvatar;
import io.github.katarem.remhome.identity.domain.UserAvatarRepository;
import io.github.katarem.remhome.media.domain.ImageId;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The stored avatar of a user, shown in the user menu. */
@Service
public class GetUserAvatar {

    private final UserAvatarRepository avatars;

    public GetUserAvatar(UserAvatarRepository avatars) {
        this.avatars = avatars;
    }

    /** The image of the avatar of {@code username}; empty when the user has none. */
    @Transactional(readOnly = true)
    public Optional<ImageId> imageIdOf(String username) {
        return avatars.findByUsername(username).map(UserAvatar::imageId);
    }
}
