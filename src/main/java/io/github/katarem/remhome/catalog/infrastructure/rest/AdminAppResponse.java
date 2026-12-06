package io.github.katarem.remhome.catalog.infrastructure.rest;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.identity.domain.GroupName;
import java.util.List;
import java.util.UUID;

/** An app with everything the administration UI edits. */
record AdminAppResponse(
        UUID id,
        String name,
        String url,
        String description,
        List<String> requiredGroups,
        int sortOrder,
        boolean openInNewTab,
        AppIconResponse icon) {

    static AdminAppResponse of(App app) {
        var details = app.details();
        return new AdminAppResponse(
                app.id().value(),
                details.name(),
                details.url().value(),
                details.description(),
                details.requiredGroups().stream().map(GroupName::value).toList(),
                details.sortOrder(),
                details.openInNewTab(),
                AppIconResponse.of(app.icon()));
    }
}
