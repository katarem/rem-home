package io.github.katarem.remhome.identity.infrastructure.security;

import java.net.InetAddress;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.security.web.util.matcher.IpAddressMatcher;

/**
 * The reverse proxies whose identity and {@code X-Forwarded-*} headers rem-home believes, as a list of IP addresses or
 * CIDR ranges matched against the TCP peer address of each request.
 */
public final class TrustedProxies {

    private static final Pattern IPV4 = Pattern.compile("^(\\d{1,3})(\\.\\d{1,3}){3}$");
    private static final Pattern IPV6 = Pattern.compile("^[0-9a-fA-F:.]*:[0-9a-fA-F:.]*$");
    private static final Pattern PREFIX_LENGTH = Pattern.compile("^\\d{1,3}$");

    private final List<IpAddressMatcher> matchers;

    private TrustedProxies(List<IpAddressMatcher> matchers) {
        this.matchers = matchers;
    }

    /**
     * @param cidrs IP addresses or CIDR ranges, each of them already checked with {@link #isValidCidr(String)}
     */
    public static TrustedProxies of(List<String> cidrs) {
        cidrs.forEach(cidr -> {
            if (!isValidCidr(cidr)) {
                throw new IllegalArgumentException("Invalid trusted proxy address or CIDR range: " + cidr);
            }
        });
        return new TrustedProxies(cidrs.stream().map(IpAddressMatcher::new).toList());
    }

    /**
     * Validates an IP literal with an optional prefix length. Host names are rejected (they are never resolved, so the
     * check does not depend on DNS).
     */
    public static boolean isValidCidr(String cidr) {
        if (cidr == null) {
            return false;
        }
        var parts = cidr.split("/", -1);
        if (parts.length > 2) {
            return false;
        }
        var address = parts[0];
        if (!IPV4.matcher(address).matches() && !IPV6.matcher(address).matches()) {
            return false;
        }
        int addressBits;
        try {
            addressBits = InetAddress.ofLiteral(address).getAddress().length * Byte.SIZE;
        } catch (IllegalArgumentException invalidLiteral) {
            return false;
        }
        if (parts.length == 1) {
            return true;
        }
        if (!PREFIX_LENGTH.matcher(parts[1]).matches()) {
            return false;
        }
        return Integer.parseInt(parts[1]) <= addressBits;
    }

    /** Tells whether the peer address of a request (always an IP literal) belongs to a trusted proxy. */
    public boolean isTrusted(String remoteAddress) {
        if (remoteAddress == null || remoteAddress.isEmpty()) {
            return false;
        }
        return matchers.stream().anyMatch(matcher -> matcher.matches(remoteAddress));
    }
}
