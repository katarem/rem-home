package io.github.katarem.remhome.identity.domain;

import java.util.Optional;

public interface UserAvatarRepository {

    Optional<UserAvatar> findByUsername(String username);

    /** Like {@link #findByUsername}, locking the avatar for the rest of the transaction. */
    Optional<UserAvatar> findByUsernameForUpdate(String username);

    /** Creates or replaces the avatar of its user. */
    UserAvatar save(UserAvatar avatar);

    /** Deletes the avatar of {@code username} if it exists; its image must be deleted afterwards. */
    void delete(String username);
}
