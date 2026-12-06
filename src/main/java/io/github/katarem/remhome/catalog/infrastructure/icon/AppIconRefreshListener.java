package io.github.katarem.remhome.catalog.infrastructure.icon;

import io.github.katarem.remhome.catalog.application.RefreshAppIcon;
import io.github.katarem.remhome.catalog.domain.AppIconSourceChanged;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Obtains the icon of an app in the background once the change that needs it is committed: saving an app never waits
 * for slow or unreachable sites, and the refresh always sees the committed app.
 */
@Component
class AppIconRefreshListener {

    private final RefreshAppIcon refreshAppIcon;

    AppIconRefreshListener(RefreshAppIcon refreshAppIcon) {
        this.refreshAppIcon = refreshAppIcon;
    }

    @Async
    @TransactionalEventListener
    void onIconSourceChanged(AppIconSourceChanged event) {
        refreshAppIcon.refresh(event.appId());
    }
}
