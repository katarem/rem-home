package io.github.katarem.remhome.catalog.application;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.catalog.domain.AppRepository;
import io.github.katarem.remhome.identity.domain.CurrentUser;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The apps a user may see. Filtering happens here, on the server: apps outside the user's groups never leave it.
 * Administrators get no exception: on their home they only see the apps of their own groups.
 */
@Service
public class ListVisibleApps {

    private final AppRepository apps;

    public ListVisibleApps(AppRepository apps) {
        this.apps = apps;
    }

    @Transactional(readOnly = true)
    public List<App> visibleTo(CurrentUser user) {
        return apps.findAll().stream().filter(app -> app.isVisibleTo(user)).toList();
    }
}
