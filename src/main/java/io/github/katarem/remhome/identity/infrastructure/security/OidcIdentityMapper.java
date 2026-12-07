package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.UserAvatar;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Reads the rem-home user from the claims of the ID token and the UserInfo response. */
final class OidcIdentityMapper {

    private static final String SUBJECT_CLAIM = "sub";
    private static final String NAME_CLAIM = "name";
    private static final String EMAIL_CLAIM = "email";
    private static final String PICTURE_CLAIM = "picture";

    private final String usernameClaim;
    private final String groupsClaim;

    OidcIdentityMapper(String usernameClaim, String groupsClaim) {
        this.usernameClaim = usernameClaim;
        this.groupsClaim = groupsClaim;
    }

    /**
     * @throws IllegalArgumentException when the claims contain neither the username claim nor {@code sub}
     */
    CurrentUser toCurrentUser(Map<String, Object> claims) {
        var username = stringClaim(claims, usernameClaim)
                .or(() -> stringClaim(claims, SUBJECT_CLAIM))
                .orElseThrow(() -> new IllegalArgumentException(
                        "The identity provider sent neither the '" + usernameClaim + "' nor the 'sub' claim"));
        return new CurrentUser(
                username,
                stringClaim(claims, NAME_CLAIM).orElse(""),
                stringClaim(claims, EMAIL_CLAIM).orElse(""),
                GroupNames.from(groupValues(claims.get(groupsClaim))));
    }

    /**
     * The URL of the user's picture (standard {@code picture} claim of the {@code profile} scope); empty when it is
     * missing or not a valid avatar source (see {@link UserAvatar#isValidSourceUrl}).
     */
    Optional<String> pictureUrl(Map<String, Object> claims) {
        return stringClaim(claims, PICTURE_CLAIM).filter(UserAvatar::isValidSourceUrl);
    }

    /** Accepts a JSON array of strings or a single comma-separated string. */
    private static List<String> groupValues(Object claim) {
        return switch (claim) {
            case Collection<?> values ->
                values.stream().filter(Objects::nonNull).map(String::valueOf).toList();
            case String value -> Arrays.asList(value.split(","));
            case null, default -> List.of();
        };
    }

    private static Optional<String> stringClaim(Map<String, Object> claims, String name) {
        return claims.get(name) instanceof String value && !value.isBlank()
                ? Optional.of(value.strip())
                : Optional.empty();
    }
}
