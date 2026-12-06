package io.github.katarem.remhome.catalog.infrastructure.persistence;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.catalog.domain.AppDetails;
import io.github.katarem.remhome.catalog.domain.AppIcon;
import io.github.katarem.remhome.catalog.domain.AppId;
import io.github.katarem.remhome.catalog.domain.AppUrl;
import io.github.katarem.remhome.identity.domain.GroupName;
import io.github.katarem.remhome.media.domain.ImageId;
import java.util.stream.Collectors;

final class AppEntityMapper {

    private AppEntityMapper() {}

    static App toDomain(AppEntity entity) {
        var details = new AppDetails(
                entity.name,
                new AppUrl(entity.url),
                entity.description,
                entity.requiredGroups.stream().map(GroupName::new).collect(Collectors.toSet()),
                entity.sortOrder,
                entity.openInNewTab);
        var icon = new AppIcon(
                entity.iconMode,
                entity.iconRef,
                entity.iconImageId == null ? null : new ImageId(entity.iconImageId),
                entity.iconUpdatedAt);
        return new App(new AppId(entity.getId()), details, icon);
    }

    static void copy(App app, AppEntity entity) {
        var details = app.details();
        entity.name = details.name();
        entity.url = details.url().value();
        entity.description = details.description();
        var groups = details.requiredGroups().stream().map(GroupName::value).collect(Collectors.toSet());
        entity.requiredGroups.retainAll(groups);
        entity.requiredGroups.addAll(groups);
        entity.sortOrder = details.sortOrder();
        entity.openInNewTab = details.openInNewTab();
        var icon = app.icon();
        entity.iconMode = icon.mode();
        entity.iconRef = icon.ref();
        entity.iconImageId = icon.imageId() == null ? null : icon.imageId().value();
        entity.iconUpdatedAt = icon.updatedAt();
    }
}
