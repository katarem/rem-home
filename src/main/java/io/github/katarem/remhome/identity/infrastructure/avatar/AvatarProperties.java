package io.github.katarem.remhome.identity.infrastructure.avatar;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.net.Inet6Address;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Avatar pictures of OIDC users, under the {@code rem-home.avatar} prefix ({@code application.yml} maps
 * {@code REM_HOME_AVATAR_ALLOWED_HOSTS}). Invalid values fail the startup with a message that names the property.
 *
 * @param allowedHosts host names or IP addresses (any port) pictures may be downloaded from even when they are not
 *     public; lower-case, IPv6 addresses without brackets
 * @param timeout connect and read timeout of every request
 * @param maxAge age after which a picture is downloaded again at sign-in even if its URL did not change
 */
@ConfigurationProperties("rem-home.avatar")
@Validated
public record AvatarProperties(
        List<String> allowedHosts,

        @NotNull(message = "rem-home.avatar.timeout is required") Duration timeout,

        @NotNull(message = "rem-home.avatar.max-age is required") Duration maxAge) {

    /** Labels of letters, digits and inner hyphens separated by dots (IPv4 addresses included). */
    private static final Pattern HOST_NAME =
            Pattern.compile("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)*$");

    public AvatarProperties {
        allowedHosts = allowedHosts == null
                ? List.of()
                : allowedHosts.stream()
                        .map(host -> withoutBrackets(host.strip().toLowerCase(Locale.ROOT)))
                        .filter(host -> !host.isEmpty())
                        .distinct()
                        .toList();
    }

    @AssertTrue(
            message = "rem-home.avatar.allowed-hosts (REM_HOME_AVATAR_ALLOWED_HOSTS) must be a comma-separated list of "
                    + "host names or IP addresses, without scheme, port, path or wildcards (for example "
                    + "nextcloud.lan,192.168.1.20)")
    public boolean isAllowedHostsValid() {
        return allowedHosts.stream().allMatch(AvatarProperties::isHostNameOrAddress);
    }

    private static boolean isHostNameOrAddress(String host) {
        if (!host.contains(":")) {
            return HOST_NAME.matcher(host).matches();
        }
        try {
            Inet6Address.ofLiteral(host);
            return true;
        } catch (IllegalArgumentException notAnIpv6Address) {
            return false;
        }
    }

    private static String withoutBrackets(String host) {
        return host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
    }
}
