package io.github.katarem.remhome.identity.infrastructure.avatar;

import io.github.katarem.remhome.identity.domain.UserAvatar;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.DownloadFailedException;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.HostResolver;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.Reason;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Decides which URLs a picture may be downloaded from, for the first request and every redirect. Users may be able to
 * edit their own picture URL at the identity provider, and the downloaded image is served back to them, so an
 * arbitrary URL would let them read internal services through rem-home. A URL is only requested when it is an http(s)
 * URL without user info and its host is:
 *
 * <ol>
 *   <li>the origin of the OIDC issuer (same host and effective port, whatever the scheme), which rem-home already
 *       contacts for discovery, tokens and UserInfo, and where identity providers often serve their avatars;
 *   <li>one of the {@code REM_HOME_AVATAR_ALLOWED_HOSTS} (any port), the administrator's opt-in for internal hosts;
 *   <li>otherwise, a host that resolves to public addresses only, as for icons declared by third-party pages.
 * </ol>
 */
final class AvatarHostPolicy {

    private final @Nullable String issuerHost;
    private final int issuerPort;
    private final Set<String> allowedHosts;
    private final HostResolver resolver;

    AvatarHostPolicy(String issuerUri, List<String> allowedHosts) {
        this(issuerUri, allowedHosts, HostResolver.SYSTEM);
    }

    /**
     * @param issuerUri the OIDC issuer, or empty when there is none
     * @param allowedHosts lower-case host names or IP addresses, IPv6 addresses without brackets
     */
    AvatarHostPolicy(String issuerUri, List<String> allowedHosts, HostResolver resolver) {
        var issuer = issuerUri.isEmpty() ? null : URI.create(issuerUri);
        this.issuerHost = issuer == null || issuer.getHost() == null ? null : normalized(issuer.getHost());
        this.issuerPort = issuer == null ? -1 : effectivePort(issuer);
        this.allowedHosts = Set.copyOf(allowedHosts);
        this.resolver = resolver;
    }

    /**
     * @throws DownloadFailedException when {@code uri} must not be requested
     */
    void check(URI uri) throws DownloadFailedException {
        if (!isHttp(uri) || uri.getRawUserInfo() != null) {
            throw new DownloadFailedException(Reason.UNSUPPORTED_URL, "only http(s) URLs without user info");
        }
        if (uri.toString().length() > UserAvatar.MAX_SOURCE_URL_LENGTH) {
            throw new DownloadFailedException(Reason.UNSUPPORTED_URL, "URL too long");
        }
        var host = normalized(uri.getHost());
        if (isIssuerOrigin(host, effectivePort(uri)) || allowedHosts.contains(host)) {
            return;
        }
        BoundedHttpDownloader.requirePublicAddresses(uri.getHost(), resolver);
    }

    private boolean isIssuerOrigin(String host, int port) {
        return host.equals(issuerHost) && port == issuerPort;
    }

    private static boolean isHttp(URI uri) {
        return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                && uri.getHost() != null;
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() >= 0) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    /** Lower-case, and IPv6 addresses without the brackets {@link URI#getHost()} keeps. */
    private static String normalized(String host) {
        var lowerCase = host.toLowerCase(Locale.ROOT);
        return lowerCase.startsWith("[") && lowerCase.endsWith("]")
                ? lowerCase.substring(1, lowerCase.length() - 1)
                : lowerCase;
    }
}
