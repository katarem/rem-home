package io.github.katarem.remhome.catalog.application;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.catalog.domain.AppIconSourceChanged;
import io.github.katarem.remhome.catalog.domain.AppId;
import io.github.katarem.remhome.catalog.domain.AppNotFoundException;
import io.github.katarem.remhome.catalog.domain.AppRepository;
import io.github.katarem.remhome.catalog.domain.IconRefreshNotAllowedException;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administration of the app catalog. Whenever an app needs a new icon from its source, an
 * {@link AppIconSourceChanged} event is published; it is handled after the transaction commits.
 */
@Service
public class ManageApps {

    private final AppRepository apps;
    private final ImageRepository images;
    private final ApplicationEventPublisher events;

    public ManageApps(AppRepository apps, ImageRepository images, ApplicationEventPublisher events) {
        this.apps = apps;
        this.images = images;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<App> list() {
        return apps.findAll();
    }

    @Transactional(readOnly = true)
    public App get(AppId id) {
        return find(id);
    }

    @Transactional
    public App create(AppCommand command) {
        var app = apps.save(App.create(command.toDetails(), command.iconMode(), command.iconRef()));
        events.publishEvent(new AppIconSourceChanged(app.id()));
        return app;
    }

    @Transactional
    public App update(AppId id, AppCommand command) {
        var app = findForUpdate(id);
        var iconSourceChanged = app.update(command.toDetails(), command.iconMode(), command.iconRef());
        var saved = apps.save(app);
        if (iconSourceChanged) {
            events.publishEvent(new AppIconSourceChanged(id));
        }
        return saved;
    }

    /** Deletes the app and its icon image. */
    @Transactional
    public void delete(AppId id) {
        var app = findForUpdate(id);
        apps.delete(id);
        var iconImage = app.icon().imageId();
        if (iconImage != null) {
            images.delete(iconImage);
        }
    }

    /**
     * Asks for the icon to be obtained again from its source (for example after the app changed its favicon).
     *
     * @throws IconRefreshNotAllowedException when the icon was uploaded
     */
    @Transactional(readOnly = true)
    public void requestIconRefresh(AppId id) {
        var app = find(id);
        if (!app.canRefreshIcon()) {
            throw new IconRefreshNotAllowedException(id);
        }
        events.publishEvent(new AppIconSourceChanged(id));
    }

    private App find(AppId id) {
        return apps.findById(id).orElseThrow(() -> new AppNotFoundException(id));
    }

    private App findForUpdate(AppId id) {
        return apps.findByIdForUpdate(id).orElseThrow(() -> new AppNotFoundException(id));
    }
}
