package io.github.katarem.remhome.catalog.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface SpringDataAppRepository extends JpaRepository<AppEntity, UUID> {

    @Query("select app from AppEntity app left join fetch app.requiredGroups order by app.sortOrder, app.name")
    List<AppEntity> findAllWithGroupsOrdered();

    @EntityGraph(attributePaths = "requiredGroups")
    Optional<AppEntity> findWithGroupsById(UUID id);

    /**
     * Row lock of the app for the rest of the transaction. Native because PostgreSQL rejects {@code FOR UPDATE} on the
     * outer join that loads the groups.
     */
    @Query(value = "select id from apps where id = :id for no key update", nativeQuery = true)
    Optional<UUID> lockById(UUID id);
}
