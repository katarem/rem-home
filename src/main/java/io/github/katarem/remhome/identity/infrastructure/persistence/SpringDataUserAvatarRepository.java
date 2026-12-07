package io.github.katarem.remhome.identity.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataUserAvatarRepository extends JpaRepository<UserAvatarEntity, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select avatar from UserAvatarEntity avatar where avatar.username = :username")
    Optional<UserAvatarEntity> findForUpdateByUsername(String username);

    /** Deleted at once, so the image it references can be deleted right after in the same transaction. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from UserAvatarEntity avatar where avatar.username = :username")
    int deleteByUsernameWithoutLoading(String username);
}
