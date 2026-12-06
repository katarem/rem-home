package io.github.katarem.remhome.settings.infrastructure.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface SpringDataSettingsRepository extends JpaRepository<SettingsEntity, Short> {

    /** Row lock of the settings for the rest of the transaction, as the apps are locked before they change. */
    @Query(value = "select id from settings where id = :id for no key update", nativeQuery = true)
    Optional<Short> lockById(short id);
}
