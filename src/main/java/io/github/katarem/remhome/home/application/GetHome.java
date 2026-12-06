package io.github.katarem.remhome.home.application;

import io.github.katarem.remhome.catalog.application.ListVisibleApps;
import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.settings.domain.SettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetHome {

    private final SettingsRepository settings;
    private final ListVisibleApps listVisibleApps;

    public GetHome(SettingsRepository settings, ListVisibleApps listVisibleApps) {
        this.settings = settings;
        this.listVisibleApps = listVisibleApps;
    }

    @Transactional(readOnly = true)
    public HomeView forUser(CurrentUser user) {
        return new HomeView(settings.get(), listVisibleApps.visibleTo(user));
    }
}
