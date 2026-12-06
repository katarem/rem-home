package io.github.katarem.remhome.catalog.domain;

import io.github.katarem.remhome.identity.domain.GroupName;
import io.github.katarem.remhome.shared.domain.InvalidValueException;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * What an administrator edits about an app, apart from its icon.
 *
 * @param requiredGroups the user must belong to at least one of them to see the app; empty means every authenticated
 *     user sees it. Kept sorted by name.
 * @param sortOrder apps are listed by ascending sort order, then by name
 * @param openInNewTab whether the home opens the app in a new browser tab instead of the current one
 */
public record AppDetails(
        String name,
        AppUrl url,
        String description,
        Set<GroupName> requiredGroups,
        int sortOrder,
        boolean openInNewTab) {

    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_DESCRIPTION_LENGTH = 500;
    public static final int MAX_REQUIRED_GROUPS = 50;

    public AppDetails {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(url, "url must not be null");
        name = name.strip();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            throw new InvalidValueException("name", "must have between 1 and " + MAX_NAME_LENGTH + " characters");
        }
        description = description == null ? "" : description.strip();
        if (description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new InvalidValueException(
                    "description", "must have at most " + MAX_DESCRIPTION_LENGTH + " characters");
        }
        requiredGroups = sorted(requiredGroups == null ? Set.of() : requiredGroups);
        if (requiredGroups.size() > MAX_REQUIRED_GROUPS) {
            throw new InvalidValueException("requiredGroups", "must have at most " + MAX_REQUIRED_GROUPS + " groups");
        }
    }

    private static Set<GroupName> sorted(Collection<GroupName> groups) {
        var sorted = new TreeSet<>(Comparator.comparing(GroupName::value));
        sorted.addAll(groups);
        return Collections.unmodifiableSortedSet(sorted);
    }
}
