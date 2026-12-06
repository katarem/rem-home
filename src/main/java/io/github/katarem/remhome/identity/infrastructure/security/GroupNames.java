package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.domain.GroupName;
import java.util.LinkedHashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Turns the raw group values sent by an identity provider into {@link GroupName}s. */
final class GroupNames {

    private static final Logger log = LoggerFactory.getLogger(GroupNames.class);

    private GroupNames() {}

    /** Trims every value and skips blank ones and those that are not valid group names (they can never match). */
    static Set<GroupName> from(Iterable<String> rawValues) {
        var groups = new LinkedHashSet<GroupName>();
        int ignored = 0;
        for (var rawValue : rawValues) {
            var value = rawValue == null ? "" : rawValue.strip();
            if (value.isEmpty()) {
                continue;
            }
            if (GroupName.isValid(value)) {
                groups.add(new GroupName(value));
            } else {
                ignored++;
            }
        }
        if (ignored > 0) {
            log.debug(
                    "Ignored {} group(s) that are not valid group names (they contain whitespace or are too long)",
                    ignored);
        }
        return groups;
    }
}
