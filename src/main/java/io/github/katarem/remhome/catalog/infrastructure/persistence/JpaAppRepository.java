package io.github.katarem.remhome.catalog.infrastructure.persistence;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.catalog.domain.AppId;
import io.github.katarem.remhome.catalog.domain.AppRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaAppRepository implements AppRepository {

    private final SpringDataAppRepository apps;

    JpaAppRepository(SpringDataAppRepository apps) {
        this.apps = apps;
    }

    @Override
    public List<App> findAll() {
        return apps.findAllWithGroupsOrdered().stream()
                .map(AppEntityMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<App> findById(AppId id) {
        return apps.findWithGroupsById(id.value()).map(AppEntityMapper::toDomain);
    }

    @Override
    public Optional<App> findByIdForUpdate(AppId id) {
        return apps.lockById(id.value()).flatMap(apps::findWithGroupsById).map(AppEntityMapper::toDomain);
    }

    @Override
    public App save(App app) {
        var entity = apps.findWithGroupsById(app.id().value())
                .orElseGet(() -> new AppEntity(app.id().value()));
        AppEntityMapper.copy(app, entity);
        return AppEntityMapper.toDomain(apps.saveAndFlush(entity));
    }

    @Override
    public void delete(AppId id) {
        apps.deleteById(id.value());
    }
}
