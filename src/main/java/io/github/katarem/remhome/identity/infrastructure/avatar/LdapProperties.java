package io.github.katarem.remhome.identity.infrastructure.avatar;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.regex.Pattern;
import javax.naming.InvalidNameException;
import javax.naming.ldap.LdapName;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The LDAP directory avatars are read from (OIDC mode only), under the {@code rem-home.ldap} prefix
 * ({@code application.yml} maps the {@code REM_HOME_LDAP_...} variables). Disabled when the URL is empty. Validated in
 * every mode, so a typo fails the startup with a message that names the variable.
 *
 * @param url {@code ldap://host[:port]} or {@code ldaps://host[:port]}; empty to disable the feature
 * @param bindDn the distinguished name rem-home binds as (a read-only user)
 * @param bindPassword the password of {@code bindDn}; never printed
 * @param userBaseDn the subtree users are searched in
 * @param userFilter the search filter of a user, where {@code {0}} is the username (escaped by JNDI)
 * @param photoAttribute the binary attribute holding the photo
 * @param timeout connect and read timeout of a lookup
 */
@ConfigurationProperties("rem-home.ldap")
@Validated
public record LdapProperties(
        String url,
        String bindDn,
        String bindPassword,
        String userBaseDn,
        String userFilter,
        String photoAttribute,

        @NotNull(message = "rem-home.ldap.timeout is required") Duration timeout) {

    /** LLDAP (and most OpenLDAP) users: {@code inetOrgPerson} entries whose login is {@code uid}. */
    public static final String DEFAULT_USER_FILTER = "(&(objectClass=person)(uid={0}))";

    public static final String DEFAULT_PHOTO_ATTRIBUTE = "jpegPhoto";

    /** Scheme, host name, IPv4 or bracketed IPv6 address and optional port: no DN, filter or second URL. */
    private static final Pattern URL =
            Pattern.compile("^ldaps?://(\\[[0-9A-Fa-f:.]+\\]|[A-Za-z0-9.-]+)(:[0-9]{1,5})?/?$");

    private static final Pattern FILTER_PLACEHOLDER = Pattern.compile("\\{(\\d+)}");

    private static final Pattern ATTRIBUTE_NAME = Pattern.compile("^[A-Za-z][A-Za-z0-9-]*$");

    public LdapProperties {
        url = stripped(url);
        bindDn = stripped(bindDn);
        // The password is kept as given: leading or trailing spaces may be part of it.
        bindPassword = bindPassword == null ? "" : bindPassword;
        userBaseDn = stripped(userBaseDn);
        userFilter = stripped(userFilter);
        if (userFilter.isEmpty()) {
            userFilter = DEFAULT_USER_FILTER;
        }
        photoAttribute = stripped(photoAttribute);
        if (photoAttribute.isEmpty()) {
            photoAttribute = DEFAULT_PHOTO_ATTRIBUTE;
        }
    }

    public boolean isEnabled() {
        return !url.isEmpty();
    }

    @AssertTrue(
            message = "rem-home.ldap.url (REM_HOME_LDAP_URL) must be an ldap:// or ldaps:// URL with a host and an "
                    + "optional port, without base DN or filter (for example ldap://lldap:3890)")
    public boolean isUrlValid() {
        return url.isEmpty() || URL.matcher(url).matches();
    }

    @AssertTrue(
            message = "rem-home.ldap.url (REM_HOME_LDAP_URL) is required when REM_HOME_LDAP_BIND_DN, "
                    + "REM_HOME_LDAP_BIND_PASSWORD or REM_HOME_LDAP_USER_BASE_DN is set")
    public boolean isUrlSetWhenDirectoryIsConfigured() {
        return isEnabled() || (bindDn.isEmpty() && bindPassword.isEmpty() && userBaseDn.isEmpty());
    }

    @AssertTrue(
            message = "rem-home.ldap.bind-dn (REM_HOME_LDAP_BIND_DN) must be a distinguished name when "
                    + "REM_HOME_LDAP_URL is set (for example uid=rem-home,ou=people,dc=example,dc=com)")
    public boolean isBindDnValid() {
        return !isEnabled() || isDistinguishedName(bindDn);
    }

    @AssertTrue(
            message = "rem-home.ldap.bind-password (REM_HOME_LDAP_BIND_PASSWORD) is required when "
                    + "REM_HOME_LDAP_URL is set")
    public boolean isBindPasswordValid() {
        return !isEnabled() || !bindPassword.isEmpty();
    }

    @AssertTrue(
            message = "rem-home.ldap.user-base-dn (REM_HOME_LDAP_USER_BASE_DN) must be a distinguished name when "
                    + "REM_HOME_LDAP_URL is set (for example ou=people,dc=example,dc=com)")
    public boolean isUserBaseDnValid() {
        return !isEnabled() || isDistinguishedName(userBaseDn);
    }

    @AssertTrue(
            message = "rem-home.ldap.user-filter (REM_HOME_LDAP_USER_FILTER) must be an LDAP filter in parentheses "
                    + "with {0} as the only placeholder, for the username (for example "
                    + DEFAULT_USER_FILTER
                    + ")")
    public boolean isUserFilterValid() {
        if (!userFilter.startsWith("(") || !userFilter.endsWith(")") || !userFilter.contains("{0}")) {
            return false;
        }
        return FILTER_PLACEHOLDER
                .matcher(userFilter)
                .results()
                .allMatch(match -> match.group(1).equals("0"));
    }

    @AssertTrue(
            message = "rem-home.ldap.photo-attribute (REM_HOME_LDAP_PHOTO_ATTRIBUTE) must be an LDAP attribute name "
                    + "(for example jpegPhoto)")
    public boolean isPhotoAttributeValid() {
        return ATTRIBUTE_NAME.matcher(photoAttribute).matches();
    }

    /** Never print the bind password. */
    @Override
    public String toString() {
        return "LdapProperties[url=" + url + ", bindDn=" + bindDn + ", userBaseDn=" + userBaseDn + ", userFilter="
                + userFilter + ", photoAttribute=" + photoAttribute + ", timeout=" + timeout + "]";
    }

    private static boolean isDistinguishedName(String value) {
        if (value.isEmpty()) {
            return false;
        }
        try {
            new LdapName(value);
            return true;
        } catch (InvalidNameException notADistinguishedName) {
            return false;
        }
    }

    private static String stripped(String value) {
        return value == null ? "" : value.strip();
    }
}
