package io.github.katarem.remhome.identity.infrastructure.avatar;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.identity.application.DirectoryPhoto;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageContentType;
import io.github.katarem.remhome.support.LdapServerMock;
import io.github.katarem.remhome.support.TestImages;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** The JNDI reader against an in-memory LDAP directory laid out like LLDAP ({@link LdapServerMock}). */
@ExtendWith(OutputCaptureExtension.class)
class LdapDirectoryPhotoReaderTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final LdapServerMock ldap = LdapServerMock.instance();

    @BeforeEach
    void resetDirectory() {
        ldap.reset();
    }

    private static LdapProperties properties(String url, String userBaseDn, Duration timeout) {
        return new LdapProperties(
                url,
                LdapServerMock.BIND_DN,
                LdapServerMock.BIND_PASSWORD,
                userBaseDn,
                LdapProperties.DEFAULT_USER_FILTER,
                LdapProperties.DEFAULT_PHOTO_ATTRIBUTE,
                timeout);
    }

    private static LdapProperties propertiesWithFilter(String url, String userFilter) {
        return new LdapProperties(
                url,
                LdapServerMock.BIND_DN,
                LdapServerMock.BIND_PASSWORD,
                LdapServerMock.USERS_DN,
                userFilter,
                LdapProperties.DEFAULT_PHOTO_ATTRIBUTE,
                TIMEOUT);
    }

    private LdapDirectoryPhotoReader reader() {
        return new LdapDirectoryPhotoReader(properties(ldap.url(), LdapServerMock.USERS_DN, TIMEOUT));
    }

    @Test
    void should_return_photo_when_entry_has_jpeg_photo() {
        // when
        var photo = reader().read("alice");

        // then
        assertThat(photo).isInstanceOfSatisfying(DirectoryPhoto.Found.class, found -> {
            assertThat(found.image().content()).isEqualTo(TestImages.JPEG);
            assertThat(found.image().contentType()).isEqualTo(ImageContentType.JPEG);
        });
    }

    @Test
    void should_return_missing_when_user_not_found() {
        assertThat(reader().read("nobody")).isEqualTo(DirectoryPhoto.MISSING);
    }

    @Test
    void should_return_missing_when_entry_has_no_photo() {
        assertThat(reader().read("bob")).isEqualTo(DirectoryPhoto.MISSING);
    }

    @Test
    void should_return_missing_when_photo_is_not_an_image() {
        // given
        ldap.setPhoto("alice", TestImages.TEXT);

        // when / then
        assertThat(reader().read("alice")).isEqualTo(DirectoryPhoto.MISSING);
    }

    @Test
    void should_return_missing_when_photo_exceeds_max_avatar_bytes() {
        // given
        ldap.setPhoto("alice", TestImages.pngOfSize(Math.toIntExact(Image.MAX_AVATAR_BYTES) + 1));

        // when / then
        assertThat(reader().read("alice")).isEqualTo(DirectoryPhoto.MISSING);
    }

    @Test
    void should_return_photo_of_max_avatar_bytes() {
        // given
        ldap.setPhoto("alice", TestImages.pngOfSize(Math.toIntExact(Image.MAX_AVATAR_BYTES)));

        // when / then
        assertThat(reader().read("alice")).isInstanceOf(DirectoryPhoto.Found.class);
    }

    @Test
    void should_return_unavailable_when_bind_fails() {
        // given
        ldap.setBindPassword("another-password");

        // when / then
        assertThat(reader().read("alice")).isEqualTo(DirectoryPhoto.UNAVAILABLE);
    }

    @Test
    void should_return_unavailable_when_server_is_down() throws IOException {
        // given a port nothing listens on
        int closedPort;
        try (var socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        var reader = new LdapDirectoryPhotoReader(
                properties("ldap://127.0.0.1:" + closedPort, LdapServerMock.USERS_DN, TIMEOUT));

        // when / then
        assertThat(reader.read("alice")).isEqualTo(DirectoryPhoto.UNAVAILABLE);
    }

    @Test
    void should_return_unavailable_within_timeout_when_server_is_slow() {
        // given
        ldap.delaySearches(Duration.ofSeconds(2));
        var reader =
                new LdapDirectoryPhotoReader(properties(ldap.url(), LdapServerMock.USERS_DN, Duration.ofMillis(300)));

        // when
        var startedAt = System.nanoTime();
        var photo = reader.read("alice");
        var duration = Duration.ofNanos(System.nanoTime() - startedAt);

        // then
        assertThat(photo).isEqualTo(DirectoryPhoto.UNAVAILABLE);
        assertThat(duration).isLessThan(Duration.ofMillis(1500));
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "alice)(uid=*", "*)(objectClass=*", "alice*"})
    void should_not_match_other_entries_with_filter_metacharacters(String username) {
        assertThat(reader().read(username)).isEqualTo(DirectoryPhoto.MISSING);
    }

    @Test
    void should_find_user_whose_uid_contains_filter_metacharacters() {
        // given
        ldap.addUser(LdapServerMock.USERS_DN, "o(b)*\\x", TestImages.JPEG);

        // when / then
        assertThat(reader().read("o(b)*\\x")).isInstanceOf(DirectoryPhoto.Found.class);
    }

    @Test
    void should_ignore_entries_outside_user_base_dn() {
        // given
        ldap.addUser(LdapServerMock.OTHER_DN, "carol", TestImages.JPEG);

        // when / then
        assertThat(reader().read("carol")).isEqualTo(DirectoryPhoto.MISSING);
    }

    @Test
    void should_be_unavailable_when_filter_matches_several_entries() {
        // given the same uid twice under the user base DN
        ldap.addUser(LdapServerMock.USERS_DN, "dave", TestImages.JPEG);
        ldap.addUser(LdapServerMock.OTHER_DN, "dave", TestImages.PNG);
        var reader = new LdapDirectoryPhotoReader(properties(ldap.url(), LdapServerMock.BASE_DN, TIMEOUT));

        // when / then
        assertThat(reader.read("dave")).isEqualTo(DirectoryPhoto.UNAVAILABLE);
    }

    @Test
    void should_refuse_untrusted_ldaps_certificate() {
        // given
        var reader = new LdapDirectoryPhotoReader(properties(ldap.ldapsUrl(), LdapServerMock.USERS_DN, TIMEOUT));

        // when
        var photo = reader.read("alice");

        // then
        assertThat(photo).isEqualTo(DirectoryPhoto.UNAVAILABLE);
        assertThat(ldap.simpleBinds()).isZero();
    }

    @Test
    void should_not_log_bind_password_or_username(CapturedOutput output) {
        // given
        var username = "user-to-keep-out-of-logs";
        ldap.addUser(LdapServerMock.USERS_DN, username, TestImages.TEXT);
        var reader = reader();
        assertThat(reader.read(username)).isEqualTo(DirectoryPhoto.MISSING);
        ldap.setBindPassword("another-password");

        // when
        var photo = reader.read(username);

        // then
        assertThat(photo).isEqualTo(DirectoryPhoto.UNAVAILABLE);
        assertThat(output.getAll())
                .contains("WARN")
                .contains("LDAP photo lookup failed")
                .doesNotContain(LdapServerMock.BIND_PASSWORD)
                .doesNotContain(username);
    }

    @Test
    void should_log_only_error_type_when_search_fails(CapturedOutput output) {
        // given: a filter that passes the startup checks but is unbalanced; servers may echo a failing filter, with
        // the username in it, in their diagnostic message, so no explanation of a search error reaches the log
        var username = "user-to-keep-out-of-logs";
        ldap.addUser(LdapServerMock.USERS_DN, username, TestImages.JPEG);
        var reader = new LdapDirectoryPhotoReader(propertiesWithFilter(ldap.url(), "((uid={0})"));

        // when
        var photo = reader.read(username);

        // then
        assertThat(photo).isEqualTo(DirectoryPhoto.UNAVAILABLE);
        assertThat(output.getAll())
                .contains("LDAP photo lookup failed during the search: InvalidSearchFilterException")
                .doesNotContain("Unbalanced parenthesis")
                .doesNotContain(username);
    }
}
