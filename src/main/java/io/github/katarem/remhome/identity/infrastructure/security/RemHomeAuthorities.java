package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.GroupName;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** Maps a user to Spring Security roles: everyone is {@code ROLE_USER}; members of the admin group are also admins. */
final class RemHomeAuthorities {

    static final String ADMIN_ROLE = "ADMIN";

    private static final GrantedAuthority USER = new SimpleGrantedAuthority("ROLE_USER");
    private static final GrantedAuthority ADMIN = new SimpleGrantedAuthority("ROLE_" + ADMIN_ROLE);

    private RemHomeAuthorities() {}

    static List<GrantedAuthority> of(CurrentUser user, GroupName adminGroup) {
        return user.isMemberOf(adminGroup) ? List.of(USER, ADMIN) : List.of(USER);
    }
}
