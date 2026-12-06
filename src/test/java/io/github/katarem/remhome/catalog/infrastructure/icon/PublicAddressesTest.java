package io.github.katarem.remhome.catalog.infrastructure.icon;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.UnknownHostException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PublicAddressesTest {

    // IP literals only: InetAddress.getByName does not query DNS for them.
    private static InetAddress address(String literal) throws UnknownHostException {
        return InetAddress.getByName(literal);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "127.0.0.1",
                "127.1.2.3",
                "10.0.0.1",
                "172.16.0.1",
                "172.31.255.255",
                "192.168.1.1",
                "169.254.169.254",
                "100.64.0.1",
                "100.127.255.254",
                "0.0.0.0",
                "0.1.2.3",
                "224.0.0.1",
                "255.255.255.255",
                "::",
                "::1",
                "fe80::1",
                "fc00::1",
                "fd12:3456:789a::1",
                "ff02::1",
                "::ffff:192.168.1.1",
                "::ffff:127.0.0.1",
                "::10.0.0.1",
                "64:ff9b::c0a8:101",
                "64:ff9b::7f00:1",
                "64:ff9b:1::808:808",
                "2002:c0a8:0101::1",
                "2002:0a00:0001::1"
            })
    void should_not_consider_public_the_addresses_of_the_local_machine_or_network(String literal)
            throws UnknownHostException {
        assertThat(PublicAddresses.isPublic(address(literal))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "1.1.1.1",
                "8.8.8.8",
                "172.32.0.1",
                "100.128.0.1",
                "151.101.1.229",
                "2606:4700:4700::1111",
                "2001:4860:4860::8888",
                "::ffff:8.8.8.8",
                "64:ff9b::808:808",
                "2002:0808:0808::1"
            })
    void should_consider_public_the_addresses_of_the_internet(String literal) throws UnknownHostException {
        assertThat(PublicAddresses.isPublic(address(literal))).isTrue();
    }
}
