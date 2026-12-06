package io.github.katarem.remhome.catalog.infrastructure.icon;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/**
 * Tells addresses on the public Internet from those of the local machine or network (loopback, private, link-local,
 * unique local, carrier-grade NAT, unspecified and multicast), which a third-party web page must not make rem-home
 * contact.
 */
final class PublicAddresses {

    private PublicAddresses() {}

    static boolean isPublic(InetAddress address) {
        if (address.isLoopbackAddress()
                || address.isAnyLocalAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return false;
        }
        var bytes = address.getAddress();
        return switch (address) {
            case Inet4Address ipv4 -> !isReservedIpv4(bytes);
            case Inet6Address ipv6 -> !isReservedIpv6(bytes);
            default -> false;
        };
    }

    private static boolean isReservedIpv4(byte[] bytes) {
        var first = Byte.toUnsignedInt(bytes[0]);
        var second = Byte.toUnsignedInt(bytes[1]);
        return first == 0 // 0.0.0.0/8 "this network"
                || (first == 100 && second >= 64 && second <= 127) // 100.64.0.0/10 carrier-grade NAT (Tailscale)
                || first >= 240; // 240.0.0.0/4 reserved and 255.255.255.255 broadcast
    }

    private static boolean isReservedIpv6(byte[] bytes) {
        // fc00::/7 unique local addresses (the IPv6 private ranges).
        if ((bytes[0] & 0xfe) == 0xfc) {
            return true;
        }
        // ::ffff:0:0/96 IPv4-mapped (Java usually converts them to Inet4Address) and ::/96 IPv4-compatible: judged by
        // the embedded IPv4 address.
        if (isZero(bytes, 0, 10) && (isZero(bytes, 10, 12) || (bytes[10] == (byte) 0xff && bytes[11] == (byte) 0xff))) {
            try {
                var embedded = InetAddress.getByAddress(Arrays.copyOfRange(bytes, 12, 16));
                return !isPublic(embedded);
            } catch (UnknownHostException invalidLength) {
                // Not reachable: four bytes are always a valid IPv4 address.
                return true;
            }
        }
        return false;
    }

    private static boolean isZero(byte[] bytes, int from, int to) {
        for (var index = from; index < to; index++) {
            if (bytes[index] != 0) {
                return false;
            }
        }
        return true;
    }
}
