package io.github.katarem.remhome.media.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataImageRepository extends JpaRepository<ImageEntity, UUID> {

    /** Deletes without loading the (possibly large) content first. */
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("delete from ImageEntity image where image.id = :id")
    int deleteWithoutLoading(UUID id);
}
