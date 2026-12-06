package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** Principal of a request authenticated by forward-auth headers. It has no password: the proxy authenticated it. */
final class HeaderPrincipal implements UserDetails, RemHomePrincipal {

    private final CurrentUser user;
    private final List<GrantedAuthority> authorities;

    HeaderPrincipal(CurrentUser user, List<GrantedAuthority> authorities) {
        this.user = user;
        this.authorities = List.copyOf(authorities);
    }

    @Override
    public CurrentUser toCurrentUser() {
        return user;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public String getUsername() {
        return user.username();
    }

    @Override
    public String toString() {
        return "HeaderPrincipal[" + user.username() + "]";
    }
}
