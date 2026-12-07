package io.github.katarem.remhome.shared.infrastructure.http;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/**
 * Tells addresses on the public Internet from those of the local machine or network (loopback, private, link-local,
 * unique local, carrier-grade NAT, unspecified and multicast, also when embedded in NAT64 or 6to4 addresses), which a third-party web page must not make rem-home
 * contact.
 */
public final class PublicAddresses {

    private PublicAddresses() {}

    public static boolean isPublic(InetAddress address) {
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
        // 64:ff9b:1::/48 local-use NAT64: translates to addresses of the local network.
        if (startsWith(bytes, 0x00, 0x64, 0xff, 0x9b, 0x00, 0x01)) {
            return true;
        }
        // ::ffff:0:0/96 IPv4-mapped (Java usually converts them to Inet4Address), ::/96 IPv4-compatible and
        // 64:ff9b::/96 well-known NAT64: judged by the IPv4 address in the last four bytes.
        if ((isZero(bytes, 0, 10) && (isZero(bytes, 10, 12) || (bytes[10] == (byte) 0xff && bytes[11] == (byte) 0xff)))
                || (startsWith(bytes, 0x00, 0x64, 0xff, 0x9b) && isZero(bytes, 4, 12))) {
            return !isPublicIpv4(Arrays.copyOfRange(bytes, 12, 16));
        }
        // 2002::/16 6to4: the IPv4 address follows the prefix.
        if (startsWith(bytes, 0x20, 0x02)) {
            return !isPublicIpv4(Arrays.copyOfRange(bytes, 2, 6));
        }
        return false;
    }

    private static boolean isPublicIpv4(byte[] ipv4) {
        try {
            return isPublic(InetAddress.getByAddress(ipv4));
        } catch (UnknownHostException invalidLength) {
            // Not reachable: four bytes are always a valid IPv4 address.
            return false;
        }
    }

    private static boolean startsWith(byte[] bytes, int... prefix) {
        for (var index = 0; index < prefix.length; index++) {
            if (Byte.toUnsignedInt(bytes[index]) != prefix[index]) {
                return false;
            }
        }
        return true;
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
