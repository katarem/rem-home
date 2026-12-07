package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.GroupName;
import io.github.katarem.remhome.identity.domain.UserSignedIn;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.util.StringUtils;

/**
 * Loads the OIDC user (ID token plus UserInfo, where providers such as Authelia put the groups by default) and maps it
 * to a {@link RemHomeOidcUser} with the configured username and groups claims. Each successful sign-in publishes a
 * {@link UserSignedIn} event with the user's picture URL; its avatar is refreshed in the background.
 */
final class RemHomeOidcUserService extends OidcUserService {

    private static final String INVALID_USER_INFO = "invalid_user_info";

    private final OidcIdentityMapper identityMapper;
    private final GroupName adminGroup;
    private final ApplicationEventPublisher events;

    RemHomeOidcUserService(OidcIdentityMapper identityMapper, GroupName adminGroup, ApplicationEventPublisher events) {
        this.identityMapper = identityMapper;
        this.adminGroup = adminGroup;
        this.events = events;
        setRetrieveUserInfo(request -> StringUtils.hasText(request.getClientRegistration()
                .getProviderDetails()
                .getUserInfoEndpoint()
                .getUri()));
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) {
        var oidcUser = super.loadUser(userRequest);
        CurrentUser user;
        try {
            user = identityMapper.toCurrentUser(oidcUser.getClaims());
        } catch (IllegalArgumentException invalidIdentity) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(INVALID_USER_INFO, invalidIdentity.getMessage(), null), invalidIdentity);
        }
        events.publishEvent(new UserSignedIn(
                user.username(), identityMapper.pictureUrl(oidcUser.getClaims()).orElse(null)));
        return new RemHomeOidcUser(
                RemHomeAuthorities.of(user, adminGroup), oidcUser.getIdToken(), oidcUser.getUserInfo(), user);
    }
}
