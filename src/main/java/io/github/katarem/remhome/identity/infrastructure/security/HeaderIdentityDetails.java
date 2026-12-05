package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.domain.GroupName;
import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.security.authentication.AuthenticationDetailsSource;

/**
 * Identity attributes, other than the username, read from the forward-auth headers of a request.
 *
 * @param displayName value of the name header, or an empty string
 * @param email value of the email header, or an empty string
 * @param groups groups split from the groups header
 */
record HeaderIdentityDetails(String displayName, String email, Set<GroupName> groups) {

    /** Reads the details when the pre-authentication filter authenticates a request. */
    static final class Source implements AuthenticationDetailsSource<HttpServletRequest, HeaderIdentityDetails> {

        private final RemHomeProperties.Header headers;
        private final Pattern groupsSeparator;

        Source(RemHomeProperties.Header headers) {
            this.headers = headers;
            this.groupsSeparator = Pattern.compile(Pattern.quote(headers.groupsSeparator()));
        }

        @Override
        public HeaderIdentityDetails buildDetails(HttpServletRequest request) {
            return new HeaderIdentityDetails(
                    headerValue(request, headers.name()),
                    headerValue(request, headers.email()),
                    splitGroups(headerValue(request, headers.groups())));
        }

        private Set<GroupName> splitGroups(String rawGroups) {
            return GroupNames.from(Arrays.asList(groupsSeparator.split(rawGroups)));
        }

        private static String headerValue(HttpServletRequest request, String headerName) {
            var value = HeaderValues.decode(request.getHeader(headerName));
            return value == null ? "" : value.strip();
        }
    }
}
