package io.github.katarem.remhome.catalog.domain;

import java.util.List;
import java.util.Optional;

public interface AppRepository {

    /** Every app, by ascending sort order and then by name. */
    List<App> findAll();

    Optional<App> findById(AppId id);

    App save(App app);

    void delete(AppId id);
}
