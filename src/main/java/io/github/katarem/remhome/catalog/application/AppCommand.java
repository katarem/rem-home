package io.github.katarem.remhome.catalog.application;

import io.github.katarem.remhome.catalog.domain.AppDetails;
import io.github.katarem.remhome.catalog.domain.AppUrl;
import io.github.katarem.remhome.catalog.domain.IconMode;
import io.github.katarem.remhome.identity.domain.GroupName;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/** Data of an app to create or update. */
public record AppCommand(
        String name,
        String url,
        String description,
        List<String> requiredGroups,
        int sortOrder,
        boolean openInNewTab,
        IconMode iconMode,
        @Nullable String iconRef) {

    AppDetails toDetails() {
        return new AppDetails(
                name,
                new AppUrl(url),
                description,
                requiredGroups.stream().map(GroupName::new).collect(Collectors.toSet()),
                sortOrder,
                openInNewTab);
    }
}
