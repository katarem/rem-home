package io.github.katarem.remhome.identity.infrastructure.config;

import io.github.katarem.remhome.identity.domain.GroupName;
import io.github.katarem.remhome.identity.infrastructure.security.TrustedProxies;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Typed configuration under the {@code rem-home} prefix. {@code application.yml} maps every {@code REM_HOME_*}
 * environment variable to these properties. Invalid or incomplete configuration fails the startup with a message that
 * names the offending property, so a misconfigured instance never runs.
 */
@ConfigurationProperties("rem-home")
@Validated
public record RemHomeProperties(
        @Valid Auth auth,
        String adminGroup,

        @Pattern(regexp = HTTP_URL_OR_EMPTY, message = "rem-home.account-url (REM_HOME_ACCOUNT_URL) " + URL_MESSAGE)
        String accountUrl,

        @Pattern(regexp = HTTP_URL_OR_EMPTY, message = "rem-home.logout-url (REM_HOME_LOGOUT_URL) " + URL_MESSAGE)
        String logoutUrl,

        @Pattern(regexp = HTTP_URL_OR_EMPTY, message = "rem-home.public-url (REM_HOME_PUBLIC_URL) " + URL_MESSAGE)
        String publicUrl,

        List<String> trustedProxies) {

    static final String HTTP_URL_OR_EMPTY = "^$|^https?://\\S+$";
    static final String URL_MESSAGE = "must be an absolute http(s) URL";

    public RemHomeProperties {
        auth = Objects.requireNonNullElseGet(auth, () -> new Auth(null, null, null));
        adminGroup = Objects.requireNonNullElse(adminGroup, "").strip();
        accountUrl = Objects.requireNonNullElse(accountUrl, "").strip();
        logoutUrl = Objects.requireNonNullElse(logoutUrl, "").strip();
        publicUrl =
                withoutTrailingSlash(Objects.requireNonNullElse(publicUrl, "").strip());
        trustedProxies = trustedProxies == null
                ? List.of()
                : trustedProxies.stream()
                        .map(String::strip)
                        .filter(cidr -> !cidr.isEmpty())
                        .toList();
    }

    /** Whether users reach rem-home over TLS, as declared by the public URL (often terminated by a reverse proxy). */
    public boolean isPublishedOverHttps() {
        return publicUrl.startsWith("https://");
    }

    public GroupName adminGroupName() {
        return new GroupName(adminGroup);
    }

    @AssertTrue(
            message = "rem-home.admin-group (REM_HOME_ADMIN_GROUP) must be a group name without commas or whitespace")
    public boolean isAdminGroupValid() {
        return GroupName.isValid(adminGroup);
    }

    @AssertTrue(
            message =
                    "rem-home.trusted-proxies (REM_HOME_TRUSTED_PROXIES) must be a comma-separated list of IP addresses "
                            + "or CIDR ranges (for example 172.18.0.0/16,::1/128)")
    public boolean isTrustedProxiesValid() {
        return trustedProxies.stream().allMatch(TrustedProxies::isValidCidr);
    }

    @AssertTrue(message = "rem-home.logout-url (REM_HOME_LOGOUT_URL) is required when rem-home.auth.mode is 'header'")
    public boolean isLogoutUrlSetForHeaderMode() {
        return auth.mode() != AuthMode.HEADER || !logoutUrl.isEmpty();
    }

    @AssertTrue(
            message =
                    "rem-home.trusted-proxies (REM_HOME_TRUSTED_PROXIES) must not be empty when rem-home.auth.mode is "
                            + "'header': identity headers are only accepted from trusted proxies")
    public boolean isTrustedProxiesSetForHeaderMode() {
        return auth.mode() != AuthMode.HEADER || !trustedProxies.isEmpty();
    }

    private static String withoutTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    /** How users are authenticated. */
    public enum AuthMode {
        /** rem-home is an OpenID Connect client of the identity provider. */
        OIDC,
        /** A reverse proxy authenticates users (forward-auth) and sends the identity in request headers. */
        HEADER
    }

    public record Auth(
            @NotNull(message = "rem-home.auth.mode (REM_HOME_AUTH_MODE) is required and must be 'oidc' or 'header'")
            AuthMode mode,

            @Valid Oidc oidc,
            @Valid Header header) {

        public Auth {
            oidc = Objects.requireNonNullElseGet(oidc, () -> new Oidc(null, null, null, null, null, null));
            header = Objects.requireNonNullElseGet(header, () -> new Header(null, null, null, null, null));
        }

        @AssertTrue(
                message =
                        "rem-home.auth.oidc.issuer-uri, rem-home.auth.oidc.client-id and rem-home.auth.oidc.client-secret "
                                + "(REM_HOME_AUTH_OIDC_ISSUER_URI, REM_HOME_AUTH_OIDC_CLIENT_ID, REM_HOME_AUTH_OIDC_CLIENT_SECRET) "
                                + "are required when rem-home.auth.mode is 'oidc'")
        public boolean isOidcClientSetForOidcMode() {
            return mode != AuthMode.OIDC
                    || !(oidc.issuerUri().isEmpty()
                            || oidc.clientId().isEmpty()
                            || oidc.clientSecret().isEmpty());
        }

        @AssertTrue(
                message = "rem-home.auth.oidc.scopes (REM_HOME_AUTH_OIDC_SCOPES) must include 'openid' when "
                        + "rem-home.auth.mode is 'oidc'")
        public boolean isOpenidScopeSetForOidcMode() {
            return mode != AuthMode.OIDC || oidc.scopes().contains("openid");
        }
    }

    public record Oidc(
            @Pattern(
                    regexp = HTTP_URL_OR_EMPTY,
                    message = "rem-home.auth.oidc.issuer-uri (REM_HOME_AUTH_OIDC_ISSUER_URI) " + URL_MESSAGE)
            String issuerUri,

            String clientId,
            String clientSecret,
            List<String> scopes,

            @NotBlank(message = "rem-home.auth.oidc.groups-claim (REM_HOME_AUTH_OIDC_GROUPS_CLAIM) must not be blank")
            String groupsClaim,

            @NotBlank(
                    message = "rem-home.auth.oidc.username-claim (REM_HOME_AUTH_OIDC_USERNAME_CLAIM) must not be blank")
            String usernameClaim) {

        public Oidc {
            issuerUri = Objects.requireNonNullElse(issuerUri, "").strip();
            clientId = Objects.requireNonNullElse(clientId, "").strip();
            clientSecret = Objects.requireNonNullElse(clientSecret, "");
            scopes = scopes == null
                    ? List.of()
                    : scopes.stream()
                            .map(String::strip)
                            .filter(scope -> !scope.isEmpty())
                            .distinct()
                            .toList();
            groupsClaim = Objects.requireNonNullElse(groupsClaim, "").strip();
            usernameClaim = Objects.requireNonNullElse(usernameClaim, "").strip();
        }

        /** Never print the client secret. */
        @Override
        public String toString() {
            return "Oidc[issuerUri=" + issuerUri + ", clientId=" + clientId + ", scopes=" + scopes + ", groupsClaim="
                    + groupsClaim + ", usernameClaim=" + usernameClaim + "]";
        }
    }

    public record Header(
            @NotBlank(message = "rem-home.auth.header.user (REM_HOME_AUTH_HEADER_USER) must not be blank")
            String user,

            @NotBlank(message = "rem-home.auth.header.groups (REM_HOME_AUTH_HEADER_GROUPS) must not be blank")
            String groups,

            @NotBlank(message = "rem-home.auth.header.name (REM_HOME_AUTH_HEADER_NAME) must not be blank")
            String name,

            @NotBlank(message = "rem-home.auth.header.email (REM_HOME_AUTH_HEADER_EMAIL) must not be blank")
            String email,

            @NotEmpty(
                    message =
                            "rem-home.auth.header.groups-separator (REM_HOME_AUTH_HEADER_GROUPS_SEPARATOR) must not be empty")
            String groupsSeparator) {

        public Header {
            user = Objects.requireNonNullElse(user, "").strip();
            groups = Objects.requireNonNullElse(groups, "").strip();
            name = Objects.requireNonNullElse(name, "").strip();
            email = Objects.requireNonNullElse(email, "").strip();
            groupsSeparator = Objects.requireNonNullElse(groupsSeparator, "");
        }

        /** Names of every identity header, which must only be trusted when they come from a trusted proxy. */
        public List<String> identityHeaderNames() {
            return List.of(user, groups, name, email);
        }
    }
}
