package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.GroupName;
import java.util.Set;
import org.springframework.security.core.userdetails.AuthenticationUserDetailsService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;

/** Builds the user of a forward-auth request from its username header and the {@link HeaderIdentityDetails}. */
final class HeaderAuthenticationUserDetailsService
        implements AuthenticationUserDetailsService<PreAuthenticatedAuthenticationToken> {

    private final GroupName adminGroup;

    HeaderAuthenticationUserDetailsService(GroupName adminGroup) {
        this.adminGroup = adminGroup;
    }

    @Override
    public UserDetails loadUserDetails(PreAuthenticatedAuthenticationToken token) {
        var username = HeaderValues.decode(String.valueOf(token.getPrincipal()));
        if (username.isBlank()) {
            throw new UsernameNotFoundException("The username header is empty");
        }
        var details = token.getDetails() instanceof HeaderIdentityDetails headerDetails
                ? headerDetails
                : new HeaderIdentityDetails("", "", Set.of());
        var user = new CurrentUser(username, details.displayName(), details.email(), details.groups());
        return new HeaderPrincipal(user, RemHomeAuthorities.of(user, adminGroup));
    }
}
