package io.github.katarem.remhome.catalog.domain;

import java.util.List;
import java.util.Optional;

public interface AppRepository {

    /** Every app, by ascending sort order and then by name. */
    List<App> findAll();

    Optional<App> findById(AppId id);

    /**
     * Like {@link #findById}, but the app stays locked until the transaction ends: changes of its icon (upload,
     * discovery, edition, deletion) are serialized, so none of them leaves an unreferenced image behind.
     */
    Optional<App> findByIdForUpdate(AppId id);

    App save(App app);

    void delete(AppId id);
}
