package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.GroupName;
import java.io.Serial;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

/**
 * OIDC principal stored in the HTTP session. It keeps the ID token (needed as {@code id_token_hint} on logout) and the
 * already mapped identity as plain serializable values.
 */
final class RemHomeOidcUser extends DefaultOidcUser implements RemHomePrincipal {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final String SUBJECT_CLAIM = "sub";

    private final String username;
    private final String displayName;
    private final String email;
    private final List<String> groups;

    RemHomeOidcUser(
            Collection<? extends GrantedAuthority> authorities,
            OidcIdToken idToken,
            OidcUserInfo userInfo,
            CurrentUser user) {
        super(authorities, idToken, userInfo, SUBJECT_CLAIM);
        this.username = user.username();
        this.displayName = user.displayName();
        this.email = user.email();
        this.groups = user.groups().stream().map(GroupName::value).toList();
    }

    @Override
    public CurrentUser toCurrentUser() {
        var groupNames = new LinkedHashSet<GroupName>();
        groups.forEach(group -> groupNames.add(new GroupName(group)));
        return new CurrentUser(username, displayName, email, groupNames);
    }
}
