package io.github.katarem.remhome.identity.infrastructure.avatar;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static io.github.katarem.remhome.support.ResponseBodies.bodyOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.LdapServerMock;
import io.github.katarem.remhome.support.OidcLoginFlow;
import io.github.katarem.remhome.support.OidcModeIntegrationTest;
import io.github.katarem.remhome.support.OidcProviderMock;
import io.github.katarem.remhome.support.TestImages;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Avatars read from the LDAP directory ({@link LdapServerMock}, where {@code alice} has a JPEG photo) after an OIDC
 * login, with the {@code picture} claim as fallback. Pictures are served by the identity provider mock under a unique
 * path per test.
 */
@OidcModeIntegrationTest
class LdapUserAvatarIT {

    private static final String ISSUER_PATH = OidcProviderMock.ISSUER_PATH;
    private static final Duration REFRESH_TIMEOUT = Duration.ofSeconds(10);
    private static final String AVATAR_URL_PATTERN = "^api/images/[0-9a-f-]{36}$";

    private final WireMockServer idp = OidcProviderMock.instance().server();
    private final LdapServerMock ldap = LdapServerMock.instance();

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private JdbcClient jdbcClient;

    private String basePath;

    @DynamicPropertySource
    static void ldapDirectory(DynamicPropertyRegistry registry) {
        registry.add("rem-home.ldap.url", () -> LdapServerMock.instance().url());
        registry.add("rem-home.ldap.bind-dn", () -> LdapServerMock.BIND_DN);
        registry.add("rem-home.ldap.bind-password", () -> LdapServerMock.BIND_PASSWORD);
        registry.add("rem-home.ldap.user-base-dn", () -> LdapServerMock.USERS_DN);
    }

    @BeforeEach
    void reset() {
        databaseCleaner.clean();
        ldap.reset();
        basePath = "/ldap-avatars/" + UUID.randomUUID();
    }

    private String stubPicture() {
        var path = basePath + "/picture.png";
        idp.stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse().withBody(TestImages.PNG).withHeader(HttpHeaders.CONTENT_TYPE, "image/png")));
        return path;
    }

    private MockHttpSession login(String username, @Nullable String picturePath) {
        var claims = new HashMap<String, Object>(Map.of("sub", "sub-" + username, "preferred_username", username));
        if (picturePath != null) {
            claims.put("picture", idp.baseUrl() + picturePath);
        }
        return OidcLoginFlow.login(mockMvc, ISSUER_PATH, claims).session();
    }

    private @Nullable String avatarUrlOf(MockHttpSession session) {
        var me = mockMvc.get().uri("/api/me").session(session).exchange();
        assertThat(me).hasStatusOk();
        return JsonPath.read(bodyOf(me), "$.avatarUrl");
    }

    private String awaitAvatarUrl(MockHttpSession session) {
        return Objects.requireNonNull(
                await().atMost(REFRESH_TIMEOUT).until(() -> avatarUrlOf(session), Objects::nonNull));
    }

    private String awaitOtherAvatarUrl(MockHttpSession session, String previousUrl) {
        return Objects.requireNonNull(await().atMost(REFRESH_TIMEOUT)
                .until(() -> avatarUrlOf(session), avatarUrl -> avatarUrl != null && !avatarUrl.equals(previousUrl)));
    }

    private MvcTestResult getImage(String imageUrl, MockHttpSession session) {
        return mockMvc.get().uri("/" + imageUrl).session(session).exchange();
    }

    private void assertImage(String imageUrl, MockHttpSession session, MediaType contentType, byte[] content) {
        var image = getImage(imageUrl, session);
        assertThat(image).hasStatusOk();
        assertThat(image).hasContentType(contentType);
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(content);
    }

    private int requestsTo(String path) {
        return idp.findAll(anyRequestedFor(urlPathEqualTo(path))).size();
    }

    private long avatarRowsOf(String username) {
        return jdbcClient
                .sql("select count(*) from user_avatars where username = :username")
                .param("username", username)
                .query(Long.class)
                .single();
    }

    private @Nullable Instant fetchedAtOf(String username) {
        return jdbcClient
                .sql("select fetched_at from user_avatars where username = :username")
                .param("username", username)
                .query(Instant.class)
                .optional()
                .orElse(null);
    }

    private long imageCount() {
        return jdbcClient.sql("select count(*) from images").query(Long.class).single();
    }

    @Test
    void should_expose_ldap_photo_as_avatar_after_login() {
        // when
        var session = login("alice", null);

        // then
        var avatarUrl = awaitAvatarUrl(session);
        assertThat(avatarUrl).matches(AVATAR_URL_PATTERN);
        assertImage(avatarUrl, session, MediaType.IMAGE_JPEG, TestImages.JPEG);
        assertThat(avatarRowsOf("alice")).isEqualTo(1);
    }

    @Test
    void should_complete_login_without_waiting_for_ldap() {
        // given
        ldap.delaySearches(Duration.ofSeconds(3));

        // when
        var startedAt = System.nanoTime();
        var session = login("alice", null);
        var loginDuration = Duration.ofNanos(System.nanoTime() - startedAt);

        // then
        assertThat(loginDuration).isLessThan(Duration.ofSeconds(1));
        var me = mockMvc.get().uri("/api/me").session(session).exchange();
        assertThat(me).bodyJson().isLenientlyEqualTo("""
                {"username": "alice", "avatarUrl": null}
                """);

        // and the photo arrives later
        assertThat(awaitAvatarUrl(session)).matches(AVATAR_URL_PATTERN);
    }

    @Test
    void should_complete_login_when_ldap_bind_fails() {
        // given
        ldap.setBindPassword("another-password");
        var picturePath = stubPicture();

        // when
        var session = login("alice", picturePath);

        // then
        var avatarUrl = awaitAvatarUrl(session);
        assertImage(avatarUrl, session, MediaType.IMAGE_PNG, TestImages.PNG);
    }

    @Test
    void should_prefer_ldap_photo_over_picture_claim() {
        // given
        var picturePath = stubPicture();

        // when
        var session = login("alice", picturePath);

        // then
        var avatarUrl = awaitAvatarUrl(session);
        assertImage(avatarUrl, session, MediaType.IMAGE_JPEG, TestImages.JPEG);
        await().during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(3))
                .until(() -> requestsTo(picturePath) == 0 && avatarUrl.equals(avatarUrlOf(session)));
    }

    @Test
    void should_show_changed_ldap_photo_after_next_login_and_delete_old_image() {
        // given
        var firstUrl = awaitAvatarUrl(login("alice", null));
        var imagesBefore = imageCount();
        ldap.setPhoto("alice", TestImages.PNG);

        // when
        var session = login("alice", null);

        // then
        var secondUrl = awaitOtherAvatarUrl(session, firstUrl);
        assertThat(secondUrl).matches(AVATAR_URL_PATTERN);
        assertImage(secondUrl, session, MediaType.IMAGE_PNG, TestImages.PNG);
        assertThat(getImage(firstUrl, session)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(avatarRowsOf("alice")).isEqualTo(1);
        assertThat(imageCount()).isEqualTo(imagesBefore);
    }

    @Test
    void should_keep_image_when_ldap_photo_is_unchanged() {
        // given
        var avatarUrl = awaitAvatarUrl(login("alice", null));
        var firstFetchedAt = Objects.requireNonNull(fetchedAtOf("alice"));
        var imagesBefore = imageCount();

        // when
        var session = login("alice", null);

        // then the directory was read again, and the same image kept
        await().atMost(REFRESH_TIMEOUT).until(() -> {
            var fetchedAt = fetchedAtOf("alice");
            return fetchedAt != null && fetchedAt.isAfter(firstFetchedAt);
        });
        await().during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(3))
                .until(() -> avatarUrl.equals(avatarUrlOf(session)) && imageCount() == imagesBefore);
    }

    @Test
    void should_fall_back_to_picture_claim_when_ldap_photo_is_removed() {
        // given
        var picturePath = stubPicture();
        var directoryUrl = awaitAvatarUrl(login("alice", picturePath));
        ldap.removePhoto("alice");

        // when
        var session = login("alice", picturePath);

        // then
        var pictureUrl = awaitOtherAvatarUrl(session, directoryUrl);
        assertImage(pictureUrl, session, MediaType.IMAGE_PNG, TestImages.PNG);
        assertThat(getImage(directoryUrl, session)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(avatarRowsOf("alice")).isEqualTo(1);
        assertThat(imageCount()).isEqualTo(1);
    }

    @Test
    void should_fall_back_to_initials_when_ldap_photo_is_removed_and_no_picture_claim() {
        // given
        var directoryUrl = awaitAvatarUrl(login("alice", null));
        ldap.removePhoto("alice");

        // when
        var session = login("alice", null);

        // then
        await().atMost(REFRESH_TIMEOUT).until(() -> avatarUrlOf(session) == null);
        assertThat(getImage(directoryUrl, session)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(avatarRowsOf("alice")).isZero();
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_keep_ldap_avatar_when_directory_is_unavailable() {
        // given
        var picturePath = stubPicture();
        var avatarUrl = awaitAvatarUrl(login("alice", picturePath));
        ldap.setBindPassword("another-password");
        var bindsBefore = ldap.simpleBinds();

        // when
        var session = login("alice", picturePath);

        // then the directory was tried, and the directory avatar kept
        await().atMost(REFRESH_TIMEOUT).until(() -> ldap.simpleBinds() > bindsBefore);
        await().during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(3))
                .until(() -> avatarUrl.equals(avatarUrlOf(session)) && requestsTo(picturePath) == 0);
        assertImage(avatarUrl, session, MediaType.IMAGE_JPEG, TestImages.JPEG);
    }
}
