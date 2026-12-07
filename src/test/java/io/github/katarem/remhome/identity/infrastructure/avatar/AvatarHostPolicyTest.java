package io.github.katarem.remhome.identity.infrastructure.avatar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.DownloadFailedException;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.HostResolver;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.Reason;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AvatarHostPolicyTest {

    private static final String ISSUER = "https://auth.home.lan/";

    /** Answers from a fixed table, without DNS, and records the hosts it was asked for. */
    private final StubResolver resolver = new StubResolver(Map.of(
            "auth.home.lan", "192.168.1.5",
            "nas.home.lan", "192.168.1.10",
            "gravatar.example.com", "93.184.216.34",
            "split.example.com", "93.184.216.35"));

    private AvatarHostPolicy policy(List<String> allowedHosts) {
        return new AvatarHostPolicy(ISSUER, allowedHosts, resolver);
    }

    private static Reason rejectionOf(AvatarHostPolicy policy, String url) {
        try {
            policy.check(URI.create(url));
        } catch (DownloadFailedException rejected) {
            return rejected.reason();
        }
        throw new AssertionError("Expected " + url + " to be rejected");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://auth.home.lan/api/avatar/alice",
                "https://AUTH.home.lan:443/api/avatar/alice?size=64",
                "http://auth.home.lan:443/api/avatar/alice"
            })
    void should_allow_issuer_origin_even_on_private_address(String url) {
        assertThatCode(() -> policy(List.of()).check(URI.create(url))).doesNotThrowAnyException();
        assertThat(resolver.requestedHosts).isEmpty();
    }

    @Test
    void should_judge_issuer_host_on_another_port_by_its_addresses() {
        // given
        var policy = policy(List.of());

        // when
        var reason = rejectionOf(policy, "http://auth.home.lan/api/avatar/alice");

        // then
        assertThat(reason).isEqualTo(Reason.NON_PUBLIC_ADDRESS);
        assertThat(resolver.requestedHosts).containsExactly("auth.home.lan");
    }

    @Test
    void should_allow_allowlisted_host_on_any_port() {
        assertThatCode(() -> policy(List.of("nas.home.lan")).check(URI.create("http://NAS.home.lan:8080/alice.jpg")))
                .doesNotThrowAnyException();
        assertThat(resolver.requestedHosts).isEmpty();
    }

    @Test
    void should_allow_allowlisted_ipv6_literal_written_with_brackets_in_url() {
        assertThatCode(() -> policy(List.of("fd00::20")).check(URI.create("http://[FD00::20]:8080/alice.jpg")))
                .doesNotThrowAnyException();
    }

    @Test
    void should_reject_private_host_that_is_not_allowlisted() {
        assertThat(rejectionOf(policy(List.of("other.home.lan")), "http://nas.home.lan/alice.jpg"))
                .isEqualTo(Reason.NON_PUBLIC_ADDRESS);
    }

    @Test
    void should_reject_loopback_and_metadata_addresses() {
        var policy = policy(List.of());

        assertThat(rejectionOf(policy, "http://127.0.0.1:8080/alice.jpg")).isEqualTo(Reason.NON_PUBLIC_ADDRESS);
        assertThat(rejectionOf(policy, "http://169.254.169.254/latest/meta-data"))
                .isEqualTo(Reason.NON_PUBLIC_ADDRESS);
    }

    @Test
    void should_allow_host_with_public_addresses_only() {
        assertThatCode(() -> policy(List.of()).check(URI.create("https://gravatar.example.com/avatar/abc")))
                .doesNotThrowAnyException();
    }

    @Test
    void should_reject_host_with_any_private_address() {
        resolver.addresses.put("split.example.com", List.of("93.184.216.35", "10.0.0.7"));

        assertThat(rejectionOf(policy(List.of()), "https://split.example.com/a.png"))
                .isEqualTo(Reason.NON_PUBLIC_ADDRESS);
    }

    @Test
    void should_reject_unknown_host() {
        assertThat(rejectionOf(policy(List.of()), "https://unknown.example.com/a.png"))
                .isEqualTo(Reason.UNREACHABLE);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://alice:secret@auth.home.lan/api/avatar/alice",
                "https://alice@gravatar.example.com/avatar/abc",
                "ftp://auth.home.lan/alice.png",
                "javascript:alert(1)",
                "file:/etc/passwd"
            })
    void should_reject_urls_with_user_info_or_other_schemes(String url) {
        assertThat(rejectionOf(policy(List.of("nas.home.lan")), url)).isEqualTo(Reason.UNSUPPORTED_URL);
        assertThat(resolver.requestedHosts).isEmpty();
    }

    @Test
    void should_reject_urls_longer_than_2048_characters() {
        var url = "https://auth.home.lan/" + "a".repeat(2048);

        assertThat(rejectionOf(policy(List.of()), url)).isEqualTo(Reason.UNSUPPORTED_URL);
    }

    @Test
    void should_not_trust_any_origin_without_issuer() {
        var policy = new AvatarHostPolicy("", List.of(), resolver);

        assertThatThrownBy(() -> policy.check(URI.create("https://auth.home.lan/api/avatar/alice")))
                .isInstanceOf(DownloadFailedException.class);
    }

    private static final class StubResolver implements HostResolver {

        final Map<String, List<String>> addresses = new HashMap<>();
        final List<String> requestedHosts = new ArrayList<>();

        StubResolver(Map<String, String> singleAddresses) {
            singleAddresses.forEach((host, address) -> addresses.put(host, List.of(address)));
        }

        @Override
        public InetAddress[] resolve(String host) throws UnknownHostException {
            requestedHosts.add(host);
            if (host.matches("[0-9.]+")) {
                return new InetAddress[] {InetAddress.getByName(host)};
            }
            var literals = addresses.get(host.toLowerCase(Locale.ROOT));
            if (literals == null) {
                throw new UnknownHostException(host);
            }
            var resolved = new InetAddress[literals.size()];
            for (var index = 0; index < resolved.length; index++) {
                // IP literals only: no DNS query.
                resolved[index] = InetAddress.getByAddress(
                        host, InetAddress.getByName(literals.get(index)).getAddress());
            }
            return resolved;
        }
    }
}
