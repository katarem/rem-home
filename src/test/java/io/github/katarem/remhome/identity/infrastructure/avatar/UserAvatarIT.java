package io.github.katarem.remhome.identity.infrastructure.avatar;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.notFound;
import static com.github.tomakehurst.wiremock.client.WireMock.temporaryRedirect;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static io.github.katarem.remhome.support.ResponseBodies.bodyOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.IconServerMock;
import io.github.katarem.remhome.support.OidcLoginFlow;
import io.github.katarem.remhome.support.OidcModeIntegrationTest;
import io.github.katarem.remhome.support.OidcProviderMock;
import io.github.katarem.remhome.support.TestImages;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Avatars from the OIDC {@code picture} claim. Pictures are served by the identity provider mock under a unique path
 * per test (the issuer origin, {@code http://localhost:<port>}); {@code 127.0.0.1} plays an internal host.
 */
@OidcModeIntegrationTest
class UserAvatarIT {

    private static final String ISSUER_PATH = OidcProviderMock.ISSUER_PATH;
    private static final Duration REFRESH_TIMEOUT = Duration.ofSeconds(10);
    private static final String AVATAR_URL_PATTERN = "^api/images/[0-9a-f-]{36}$";

    private final WireMockServer idp = OidcProviderMock.instance().server();
    private final IconServerMock internalHost = IconServerMock.instance();

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private JdbcClient jdbcClient;

    private String basePath;

    @BeforeEach
    void reset() {
        databaseCleaner.clean();
        basePath = "/avatars/" + UUID.randomUUID();
    }

    private String stubPicture(String name, byte[] content, String contentType) {
        var path = basePath + "/" + name;
        idp.stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse().withBody(content).withHeader(HttpHeaders.CONTENT_TYPE, contentType)));
        return path;
    }

    private String onIssuerOrigin(String path) {
        return idp.baseUrl() + path;
    }

    private MockHttpSession login(String username, @Nullable String picture) {
        var claims = new HashMap<String, Object>(Map.of("sub", "sub-" + username, "preferred_username", username));
        if (picture != null) {
            claims.put("picture", picture);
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

    private MvcTestResult getImage(String imageUrl, MockHttpSession session) {
        return mockMvc.get().uri("/" + imageUrl).session(session).exchange();
    }

    private int requestsTo(WireMockServer server, String path) {
        return server.findAll(anyRequestedFor(urlPathEqualTo(path))).size();
    }

    private long avatarRowsOf(String username) {
        return jdbcClient
                .sql("select count(*) from user_avatars where username = :username")
                .param("username", username)
                .query(Long.class)
                .single();
    }

    private long imageCount() {
        return jdbcClient.sql("select count(*) from images").query(Long.class).single();
    }

    /** For outcomes where nothing must happen: the avatar stays absent while the refresh has time to run. */
    private void assertAvatarStaysAbsent(MockHttpSession session, String username) {
        await().during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(3))
                .until(() -> avatarUrlOf(session) == null && avatarRowsOf(username) == 0);
    }

    @Test
    void should_expose_avatar_url_when_picture_claim_points_to_issuer_host() {
        // given
        var path = stubPicture("alice.png", TestImages.PNG, "image/png");

        // when
        var session = login("alice", onIssuerOrigin(path));

        // then
        var avatarUrl = awaitAvatarUrl(session);
        assertThat(avatarUrl).matches(AVATAR_URL_PATTERN);
        var image = getImage(avatarUrl, session);
        assertThat(image).hasStatusOk();
        assertThat(image).hasContentType(MediaType.IMAGE_PNG);
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.PNG);
        assertThat(avatarRowsOf("alice")).isEqualTo(1);
    }

    @Test
    void should_complete_login_without_waiting_for_picture_download() {
        // given a picture that takes 3 s to arrive
        var path = basePath + "/slow.png";
        idp.stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse()
                        .withBody(TestImages.PNG)
                        .withHeader(HttpHeaders.CONTENT_TYPE, "image/png")
                        .withFixedDelay(3000)));

        // when
        var startedAt = System.nanoTime();
        var session = login("alice", onIssuerOrigin(path));
        var loginDuration = Duration.ofNanos(System.nanoTime() - startedAt);

        // then
        assertThat(loginDuration).isLessThan(Duration.ofSeconds(1));
        var me = mockMvc.get().uri("/api/me").session(session).exchange();
        assertThat(me).bodyJson().isLenientlyEqualTo("""
                {"username": "alice", "avatarUrl": null}
                """);

        // and the picture arrives later
        assertThat(awaitAvatarUrl(session)).matches(AVATAR_URL_PATTERN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-found", "text", "too-large"})
    void should_keep_initials_when_picture_cannot_be_downloaded(String failure) {
        // given
        var path = basePath + "/" + failure;
        switch (failure) {
            case "not-found" -> idp.stubFor(get(urlPathEqualTo(path)).willReturn(notFound()));
            case "text" -> stubPicture(failure, "<html>please log in</html>".getBytes(), "image/png");
            default -> stubPicture(failure, TestImages.pngOfSize(1024 * 1024 + 1), "image/png");
        }

        // when
        var session = login("alice", onIssuerOrigin(path));

        // then
        await().atMost(REFRESH_TIMEOUT).until(() -> requestsTo(idp, path) == 1);
        assertAvatarStaysAbsent(session, "alice");
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_replace_avatar_and_delete_old_image_when_picture_url_changes() {
        // given
        var firstPath = stubPicture("first.png", TestImages.PNG, "image/png");
        var firstUrl = awaitAvatarUrl(login("alice", onIssuerOrigin(firstPath)));
        var imagesBefore = imageCount();
        var secondPath = stubPicture("second.gif", TestImages.GIF, "image/gif");

        // when
        var session = login("alice", onIssuerOrigin(secondPath));

        // then
        var secondUrl = await().atMost(REFRESH_TIMEOUT)
                .until(() -> avatarUrlOf(session), avatarUrl -> avatarUrl != null && !avatarUrl.equals(firstUrl));
        assertThat(secondUrl).matches(AVATAR_URL_PATTERN);
        var image = getImage(secondUrl, session);
        assertThat(image).hasContentType(MediaType.IMAGE_GIF);
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.GIF);
        assertThat(getImage(firstUrl, session)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(avatarRowsOf("alice")).isEqualTo(1);
        assertThat(imageCount()).isEqualTo(imagesBefore);
    }

    @Test
    void should_not_download_again_when_picture_url_is_unchanged_and_fresh() {
        // given
        var path = stubPicture("alice.png", TestImages.PNG, "image/png");
        var avatarUrl = awaitAvatarUrl(login("alice", onIssuerOrigin(path)));

        // when
        var session = login("alice", onIssuerOrigin(path));

        // then
        await().during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(3))
                .until(() -> requestsTo(idp, path) == 1 && avatarUrl.equals(avatarUrlOf(session)));
    }

    @Test
    void should_remove_avatar_when_picture_claim_disappears() {
        // given
        var path = stubPicture("alice.png", TestImages.PNG, "image/png");
        var avatarUrl = awaitAvatarUrl(login("alice", onIssuerOrigin(path)));

        // when
        var session = login("alice", null);

        // then
        await().atMost(REFRESH_TIMEOUT).until(() -> avatarUrlOf(session) == null);
        assertThat(getImage(avatarUrl, session)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(avatarRowsOf("alice")).isZero();
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_not_request_private_host_other_than_issuer() {
        // given a picture on 127.0.0.1, an internal host that is neither the issuer nor allowlisted
        var path = basePath + "/internal.png";
        internalHost
                .server()
                .stubFor(get(urlPathEqualTo(path))
                        .willReturn(aResponse()
                                .withBody(TestImages.PNG)
                                .withHeader(HttpHeaders.CONTENT_TYPE, "image/png")));

        // when
        var session = login("alice", internalHost.urlOnOtherHost(path));

        // then
        assertAvatarStaysAbsent(session, "alice");
        assertThat(requestsTo(internalHost.server(), path)).isZero();
    }

    @Test
    void should_not_follow_redirect_from_issuer_to_private_host() {
        // given
        var targetPath = basePath + "/redirect-target.png";
        internalHost
                .server()
                .stubFor(get(urlPathEqualTo(targetPath))
                        .willReturn(aResponse()
                                .withBody(TestImages.PNG)
                                .withHeader(HttpHeaders.CONTENT_TYPE, "image/png")));
        var redirectPath = basePath + "/redirect.png";
        idp.stubFor(get(urlPathEqualTo(redirectPath))
                .willReturn(temporaryRedirect(internalHost.urlOnOtherHost(targetPath))));

        // when
        var session = login("alice", onIssuerOrigin(redirectPath));

        // then
        await().atMost(REFRESH_TIMEOUT).until(() -> requestsTo(idp, redirectPath) == 1);
        assertAvatarStaysAbsent(session, "alice");
        assertThat(requestsTo(internalHost.server(), targetPath)).isZero();
    }
}
