package io.github.katarem.remhome.identity.infrastructure.persistence;

import io.github.katarem.remhome.identity.domain.UserAvatar;
import io.github.katarem.remhome.identity.domain.UserAvatarRepository;
import io.github.katarem.remhome.media.domain.ImageId;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaUserAvatarRepository implements UserAvatarRepository {

    private final SpringDataUserAvatarRepository avatars;

    JpaUserAvatarRepository(SpringDataUserAvatarRepository avatars) {
        this.avatars = avatars;
    }

    @Override
    public Optional<UserAvatar> findByUsername(String username) {
        return avatars.findById(username).map(JpaUserAvatarRepository::toDomain);
    }

    @Override
    public Optional<UserAvatar> findByUsernameForUpdate(String username) {
        return avatars.findForUpdateByUsername(username).map(JpaUserAvatarRepository::toDomain);
    }

    @Override
    public UserAvatar save(UserAvatar avatar) {
        var entity = avatars.findById(avatar.username()).orElseGet(() -> new UserAvatarEntity(avatar.username()));
        entity.imageId = avatar.imageId().value();
        entity.source = avatar.source();
        entity.sourceUrl = avatar.sourceUrl();
        entity.fetchedAt = avatar.fetchedAt();
        return toDomain(avatars.saveAndFlush(entity));
    }

    @Override
    public void delete(String username) {
        avatars.deleteByUsernameWithoutLoading(username);
    }

    private static UserAvatar toDomain(UserAvatarEntity entity) {
        return new UserAvatar(
                entity.getId(), new ImageId(entity.imageId), entity.source, entity.sourceUrl, entity.fetchedAt);
    }
}
