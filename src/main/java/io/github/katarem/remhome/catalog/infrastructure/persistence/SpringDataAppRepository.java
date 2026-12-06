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
}
