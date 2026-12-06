package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TrustedProxiesTest {

    @ParameterizedTest
    @ValueSource(strings = {"127.0.0.1/32", "10.0.0.0/8", "192.168.1.10", "::1/128", "fd00::/8", "0.0.0.0/0"})
    void should_accept_ip_literals_and_cidr_ranges(String cidr) {
        // when / then
        assertThat(TrustedProxies.isValidCidr(cidr)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "localhost",
                "proxy.example.com",
                "10.0.0.0/33",
                "::1/129",
                "10.0.0.0/-1",
                "10.0.0.0/",
                "10.0.0/8",
                "256.0.0.1",
                "10.0.0.0/8/8",
                "[::1]"
            })
    void should_reject_host_names_and_malformed_ranges(String cidr) {
        // when / then
        assertThat(TrustedProxies.isValidCidr(cidr)).isFalse();
    }

    @Test
    void should_trust_only_addresses_inside_the_configured_ranges() {
        // given
        var trustedProxies = TrustedProxies.of(List.of("172.18.0.0/16", "::1/128"));

        // when / then
        assertThat(trustedProxies.isTrusted("172.18.4.2")).isTrue();
        assertThat(trustedProxies.isTrusted("0:0:0:0:0:0:0:1")).isTrue();
        assertThat(trustedProxies.isTrusted("172.19.0.1")).isFalse();
        assertThat(trustedProxies.isTrusted("203.0.113.7")).isFalse();
        assertThat(trustedProxies.isTrusted("")).isFalse();
        assertThat(trustedProxies.isTrusted(null)).isFalse();
    }

    @Test
    void should_trust_nobody_when_no_range_is_configured() {
        // given
        var trustedProxies = TrustedProxies.of(List.of());

        // when / then
        assertThat(trustedProxies.isTrusted("127.0.0.1")).isFalse();
    }

    @Test
    void should_fail_when_a_range_is_invalid() {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> TrustedProxies.of(List.of("proxy.example.com")));
    }
}
