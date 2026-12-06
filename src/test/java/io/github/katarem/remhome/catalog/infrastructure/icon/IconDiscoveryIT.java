package io.github.katarem.remhome.catalog.infrastructure.icon;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.matching;
import static com.github.tomakehurst.wiremock.client.WireMock.notFound;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.temporaryRedirect;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static io.github.katarem.remhome.support.ResponseBodies.bodyOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.catalog.domain.AppUrl;
import io.github.katarem.remhome.support.AdminApps;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderIdentity;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.IconServerMock;
import io.github.katarem.remhome.support.TestImages;
import java.time.Duration;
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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.util.unit.DataSize;

/** Automatic discovery of app icons (AUTO mode) against apps simulated with WireMock. */
@HeaderModeIntegrationTest
class IconDiscoveryIT {

    private static final Duration DISCOVERY_TIMEOUT = Duration.ofSeconds(5);

    /** Request timeout of the fetchers built by {@link #fetcherWithShortTimeout()}. */
    private static final Duration SHORT_TIMEOUT = Duration.ofMillis(500);

    /** Far below the delays of the slow responses: a fetch that waited for them would fail the test. */
    private static final Duration NO_HANG = Duration.ofSeconds(3);

    /** A minimal valid ICO: header with one 16x16 image entry. */
    private static final byte[] ICO = {0, 0, 1, 0, 1, 0, 16, 16, 0, 0, 1, 0, 32, 0, 0, 0, 0, 0, 22, 0, 0, 0};

    private final IconServerMock iconServer = IconServerMock.instance();
    private final WireMockServer server = iconServer.server();

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void reset() {
        databaseCleaner.clean();
        server.resetAll();
    }

    private static String page(String head) {
        return "<!doctype html><html><head><title>App</title>" + head + "</head><body></body></html>";
    }

    private void stubPage(String path, String head) {
        server.stubFor(get(urlPathEqualTo(path))
                .willReturn(ok(page(head)).withHeader(HttpHeaders.CONTENT_TYPE, "text/html; charset=utf-8")));
    }

    private void stubImage(String path, byte[] content, String contentType) {
        server.stubFor(get(urlPathEqualTo(path))
                .willReturn(aResponse().withBody(content).withHeader(HttpHeaders.CONTENT_TYPE, contentType)));
    }

    private UUID createApp(String name, String url) {
        return AdminApps.create(mockMvc, AdminApps.appJson(name, url));
    }

    private @Nullable String iconUrlOf(UUID appId) {
        var response = mockMvc.get()
                .uri("/api/admin/apps/{id}", appId)
                .with(HeaderIdentity.admin())
                .exchange();
        return JsonPath.read(bodyOf(response), "$.icon.imageUrl");
    }

    private String awaitIconUrl(UUID appId) {
        return Objects.requireNonNull(
                await().atMost(DISCOVERY_TIMEOUT).until(() -> iconUrlOf(appId), Objects::nonNull));
    }

    private MvcTestResult getImage(String imageUrl) {
        return mockMvc.get()
                .uri("/" + imageUrl)
                .with(HeaderIdentity.user("guest"))
                .exchange();
    }

    private long imageCount() {
        return jdbcClient.sql("select count(*) from images").query(Long.class).single();
    }

    /** Requests received for the simulated apps (the dashboard-icons fallback of other tests' apps excluded). */
    private int appRequests() {
        return server.findAll(anyRequestedFor(urlPathMatching("/apps/.*|/favicon\\.ico")))
                .size();
    }

    /** The fetcher on its own, with a short timeout, for its bounds (the application context uses 5 s). */
    private HttpIconFetcher fetcherWithShortTimeout() {
        return new HttpIconFetcher(new IconsProperties(
                iconServer.url(IconServerMock.DASHBOARD_ICONS_PATH), SHORT_TIMEOUT, DataSize.ofMegabytes(1)));
    }

    private int requestsMatching(String pathRegex) {
        return server.findAll(anyRequestedFor(urlPathMatching(pathRegex))).size();
    }

    @Test
    void should_discover_icon_declared_by_app_page_and_serve_it_without_contacting_app_again() {
        // given
        stubPage("/apps/sonarr/", """
                <link rel="icon" href="/apps/sonarr/favicon-16.gif" sizes="16x16">
                <link rel="icon" href="logo-192.png" sizes="192x192">
                """);
        stubImage("/apps/sonarr/logo-192.png", TestImages.PNG, "image/png");
        stubImage("/apps/sonarr/favicon-16.gif", TestImages.GIF, "image/gif");

        // when
        var appId = createApp("Sonarr", iconServer.url("/apps/sonarr/"));

        // then
        var iconUrl = awaitIconUrl(appId);
        var image = getImage(iconUrl);
        assertThat(image).hasStatusOk();
        assertThat(image).hasContentType(MediaType.IMAGE_PNG);
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.PNG);
        assertThat(image.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).contains("max-age=31536000");
        assertThat(imageCount()).isEqualTo(1);
        server.verify(
                getRequestedFor(urlPathEqualTo("/apps/sonarr/")).withHeader("User-Agent", matching("rem-home/.+")));

        // and when the home is loaded, only rem-home serves the icon
        var requestsBeforeHome = appRequests();
        for (var attempt = 0; attempt < 2; attempt++) {
            assertThat(mockMvc.get().uri("/api/home").with(HeaderIdentity.user("guest")))
                    .bodyJson()
                    .extractingPath("$.apps[0].iconUrl")
                    .isEqualTo(iconUrl);
        }
        assertThat(appRequests()).isEqualTo(requestsBeforeHome);
    }

    @Test
    void should_prefer_svg_of_web_app_manifest_after_same_host_redirect() {
        // given
        server.stubFor(get(urlPathEqualTo("/apps/vaultwarden")).willReturn(temporaryRedirect("/apps/vaultwarden/")));
        stubPage("/apps/vaultwarden/", """
                <link rel="manifest" href="manifest.json">
                <link rel="apple-touch-icon" href="touch.png">
                """);
        server.stubFor(get(urlPathEqualTo("/apps/vaultwarden/manifest.json")).willReturn(okJson("""
                {"icons": [
                  {"src": "icons/512.png", "sizes": "512x512", "type": "image/png"},
                  {"src": "icons/logo.svg", "sizes": "any", "type": "image/svg+xml"}
                ]}
                """)));
        stubImage("/apps/vaultwarden/icons/logo.svg", TestImages.SVG, "image/svg+xml");
        stubImage("/apps/vaultwarden/icons/512.png", TestImages.PNG, "image/png");

        // when
        var appId = createApp("Vaultwarden", iconServer.url("/apps/vaultwarden"));

        // then
        var image = getImage(awaitIconUrl(appId));
        assertThat(image).hasContentType("image/svg+xml");
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.SVG);
        server.verify(0, getRequestedFor(urlPathEqualTo("/apps/vaultwarden/icons/512.png")));
    }

    @Test
    void should_skip_candidates_that_are_not_valid_images_and_use_favicon_ico() {
        // given
        stubPage("/apps/bazarr/", """
                <link rel="icon" href="/apps/bazarr/login.png" sizes="512x512">
                <link rel="icon" href="/apps/bazarr/huge.png" sizes="256x256">
                <link rel="icon" href="/apps/bazarr/missing.png" sizes="128x128">
                """);
        stubImage("/apps/bazarr/login.png", "<html>please log in</html>".getBytes(), "image/png");
        stubImage("/apps/bazarr/huge.png", TestImages.pngOfSize(1024 * 1024 + 1), "image/png");
        server.stubFor(get(urlPathEqualTo("/apps/bazarr/missing.png")).willReturn(notFound()));
        stubImage("/favicon.ico", ICO, "image/vnd.microsoft.icon");

        // when
        var appId = createApp("Bazarr", iconServer.url("/apps/bazarr/"));

        // then
        var image = getImage(awaitIconUrl(appId));
        assertThat(image).hasContentType("image/x-icon");
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(ICO);
        assertThat(imageCount()).isEqualTo(1);
    }

    @Test
    void should_fall_back_to_dashboard_icon_when_app_redirects_to_login_portal_of_another_host() {
        // given
        server.stubFor(get(urlPathEqualTo("/apps/protected/"))
                .willReturn(temporaryRedirect(iconServer.urlOnOtherHost("/authelia/?rd=protected"))));
        stubPage("/authelia/", "<link rel=\"icon\" href=\"/authelia/logo.png\">");
        stubImage("/authelia/logo.png", TestImages.PNG, "image/png");
        stubImage(IconServerMock.dashboardIconPath("protected-app"), TestImages.GIF, "image/png");

        // when
        var appId = createApp("Protected App", iconServer.url("/apps/protected/"));

        // then
        var image = getImage(awaitIconUrl(appId));
        assertThat(image).hasContentType(MediaType.IMAGE_GIF);
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.GIF);
        server.verify(0, anyRequestedFor(urlPathMatching("/authelia/.*")));
        server.verify(0, anyRequestedFor(urlPathEqualTo("/favicon.ico")));
    }

    @Test
    void should_leave_app_without_icon_when_neither_app_nor_dashboard_icons_have_one() {
        // given
        server.stubFor(get(urlPathEqualTo("/apps/custom/")).willReturn(notFound()));
        var dashboardIconPath = IconServerMock.dashboardIconPath("my-custom-tool");

        // when
        var appId = createApp("My Custom Tool", iconServer.url("/apps/custom/"));

        // then
        await().atMost(DISCOVERY_TIMEOUT)
                .until(() -> !server.findAll(getRequestedFor(urlPathEqualTo(dashboardIconPath)))
                        .isEmpty());
        server.verify(getRequestedFor(urlPathEqualTo("/favicon.ico")));
        await().during(Duration.ofMillis(500))
                .atMost(Duration.ofSeconds(2))
                .until(() -> iconUrlOf(appId) == null && imageCount() == 0);
    }

    @Test
    void should_replace_icon_and_delete_previous_image_when_refreshed() {
        // given
        stubPage("/apps/radarr/", "<link rel=\"icon\" href=\"icon\">");
        stubImage("/apps/radarr/icon", TestImages.PNG, "image/png");
        var appId = createApp("Radarr", iconServer.url("/apps/radarr/"));
        var firstIconUrl = awaitIconUrl(appId);
        stubImage("/apps/radarr/icon", TestImages.GIF, "image/gif");

        // when
        var response = mockMvc.post()
                .uri("/api/admin/apps/{id}/icon/refresh", appId)
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.ACCEPTED);
        var secondIconUrl = await().atMost(DISCOVERY_TIMEOUT)
                .until(() -> iconUrlOf(appId), iconUrl -> iconUrl != null && !iconUrl.equals(firstIconUrl));
        assertThat(getImage(secondIconUrl).getResponse().getContentAsByteArray())
                .isEqualTo(TestImages.GIF);
        assertThat(getImage(firstIconUrl)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(imageCount()).isEqualTo(1);
    }

    @Test
    void should_keep_current_icon_when_refresh_finds_nothing() {
        // given
        stubPage("/apps/lidarr/", "<link rel=\"icon\" href=\"icon.png\">");
        stubImage("/apps/lidarr/icon.png", TestImages.PNG, "image/png");
        var appId = createApp("Lidarr", iconServer.url("/apps/lidarr/"));
        var iconUrl = awaitIconUrl(appId);
        server.resetAll();

        // when
        mockMvc.post()
                .uri("/api/admin/apps/{id}/icon/refresh", appId)
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        await().atMost(DISCOVERY_TIMEOUT)
                .until(() -> !server.findAll(
                                getRequestedFor(urlPathEqualTo(IconServerMock.dashboardIconPath("lidarr"))))
                        .isEmpty());
        await().during(Duration.ofMillis(500))
                .atMost(Duration.ofSeconds(2))
                .until(() -> iconUrl.equals(iconUrlOf(appId)) && imageCount() == 1);
        assertThat(getImage(iconUrl)).hasStatusOk();
    }

    @Test
    void should_not_fetch_icon_or_manifest_of_another_host_with_loopback_address_when_page_declares_them() {
        // given the page (on "localhost") points to another host name that resolves to a loopback address
        stubPage("/apps/crosshost/", """
                <link rel="manifest" href="%s">
                <link rel="icon" href="%s" sizes="512x512">
                """.formatted(
                        iconServer.urlOnOtherHost("/apps/crosshost/manifest.json"),
                        iconServer.urlOnOtherHost("/apps/crosshost/internal.png")));
        server.stubFor(get(urlPathEqualTo("/apps/crosshost/manifest.json"))
                .willReturn(okJson("{\"icons\": [{\"src\": \"internal.png\"}]}")));
        stubImage("/apps/crosshost/internal.png", TestImages.PNG, "image/png");
        stubImage(IconServerMock.dashboardIconPath("cross-host-app"), TestImages.GIF, "image/gif");

        // when
        var appId = createApp("Cross Host App", iconServer.url("/apps/crosshost/"));

        // then the app gets the dashboard icon and the other host was never contacted
        var image = getImage(awaitIconUrl(appId));
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.GIF);
        server.verify(0, anyRequestedFor(urlPathEqualTo("/apps/crosshost/internal.png")));
        server.verify(0, anyRequestedFor(urlPathEqualTo("/apps/crosshost/manifest.json")));
        server.verify(getRequestedFor(urlPathEqualTo("/favicon.ico")));
    }

    @Test
    void should_limit_requests_caused_by_app_page_when_it_declares_many_icons() {
        // given a page with a manifest and 50 icons, none of which exists
        var links = new StringBuilder("<link rel=\"manifest\" href=\"/apps/many/manifest.json\">");
        for (var size = 1; size <= 50; size++) {
            links.append(
                    "<link rel=\"icon\" href=\"/apps/many/icon-%d.png\" sizes=\"%dx%d\">".formatted(size, size, size));
        }
        stubPage("/apps/many/", links.toString());
        var dashboardIconPath = IconServerMock.dashboardIconPath("many-icons");

        // when
        createApp("Many Icons", iconServer.url("/apps/many/"));

        // then the manifest and the best candidates are requested, then /favicon.ico, and nothing else
        await().atMost(DISCOVERY_TIMEOUT)
                .until(() -> !server.findAll(getRequestedFor(urlPathEqualTo(dashboardIconPath)))
                        .isEmpty());
        assertThat(requestsMatching("/apps/many/.+")).isEqualTo(IconCandidateExtractor.MAX_REQUESTS - 1);
        server.verify(getRequestedFor(urlPathEqualTo("/apps/many/manifest.json")));
        server.verify(getRequestedFor(urlPathEqualTo("/apps/many/icon-50.png")));
        server.verify(0, getRequestedFor(urlPathEqualTo("/apps/many/icon-1.png")));
        server.verify(getRequestedFor(urlPathEqualTo("/favicon.ico")));
    }

    @Test
    void should_give_up_without_hanging_when_image_body_trickles_beyond_timeout() {
        // given headers arrive at once, the body over 3 s
        server.stubFor(get(urlPathEqualTo("/bounds/trickle.png"))
                .willReturn(aResponse()
                        .withBody(TestImages.PNG)
                        .withHeader(HttpHeaders.CONTENT_TYPE, "image/png")
                        .withChunkedDribbleDelay(TestImages.PNG.length, 3000)));

        try (var fetcher = fetcherWithShortTimeout()) {
            // when
            var image =
                    assertTimeoutPreemptively(NO_HANG, () -> fetcher.fromUrl(iconServer.url("/bounds/trickle.png")));

            // then
            assertThat(image).isEmpty();
        }
    }

    @Test
    void should_give_up_without_hanging_when_response_headers_take_longer_than_timeout() {
        // given
        server.stubFor(get(urlPathEqualTo("/bounds/slow.png"))
                .willReturn(aResponse()
                        .withBody(TestImages.PNG)
                        .withHeader(HttpHeaders.CONTENT_TYPE, "image/png")
                        .withFixedDelay(5000)));

        try (var fetcher = fetcherWithShortTimeout()) {
            // when
            var image = assertTimeoutPreemptively(NO_HANG, () -> fetcher.fromUrl(iconServer.url("/bounds/slow.png")));

            // then
            assertThat(image).isEmpty();
        }
    }

    @Test
    void should_follow_five_redirects_but_not_six() {
        // given /bounds/chain/0 -> 1 -> ... -> 6, which is the image
        for (var step = 0; step < 6; step++) {
            server.stubFor(get(urlPathEqualTo("/bounds/chain/" + step))
                    .willReturn(temporaryRedirect("/bounds/chain/" + (step + 1))));
        }
        stubImage("/bounds/chain/6", TestImages.PNG, "image/png");

        try (var fetcher = fetcherWithShortTimeout()) {
            // when
            var afterSixRedirects =
                    assertTimeoutPreemptively(NO_HANG, () -> fetcher.fromUrl(iconServer.url("/bounds/chain/0")));

            // then
            assertThat(afterSixRedirects).isEmpty();
            server.verify(0, getRequestedFor(urlPathEqualTo("/bounds/chain/6")));

            // and when the chain is one redirect shorter
            var afterFiveRedirects =
                    assertTimeoutPreemptively(NO_HANG, () -> fetcher.fromUrl(iconServer.url("/bounds/chain/1")));

            // then
            assertThat(afterFiveRedirects)
                    .hasValueSatisfying(found -> assertThat(found.content()).isEqualTo(TestImages.PNG));
        }
    }

    @Test
    void should_not_follow_redirect_to_file_url() {
        // given
        server.stubFor(get(urlPathEqualTo("/bounds/to-file.png"))
                .willReturn(aResponse().withStatus(302).withHeader(HttpHeaders.LOCATION, "file:/etc/passwd")));

        try (var fetcher = fetcherWithShortTimeout()) {
            // when
            var image =
                    assertTimeoutPreemptively(NO_HANG, () -> fetcher.fromUrl(iconServer.url("/bounds/to-file.png")));

            // then
            assertThat(image).isEmpty();
            server.verify(1, anyRequestedFor(urlPathMatching("/bounds/.*")));
        }
    }

    @Test
    void should_stop_discovery_when_time_budget_is_exhausted() {
        // given 9 candidates that each answer 404 just within the timeout: 3.6 s in total
        var links = new StringBuilder();
        for (var size = 1; size <= 9; size++) {
            links.append("<link rel=\"icon\" href=\"/bounds/budget/icon-%d.png\" sizes=\"%dx%d\">"
                    .formatted(size, size, size));
            server.stubFor(get(urlPathEqualTo("/bounds/budget/icon-" + size + ".png"))
                    .willReturn(notFound().withFixedDelay(400)));
        }
        stubPage("/bounds/budget/", links.toString());

        try (var fetcher = fetcherWithShortTimeout()) {
            // when
            var image = assertTimeoutPreemptively(
                    NO_HANG, () -> fetcher.fromAppPage(new AppUrl(iconServer.url("/bounds/budget/"))));

            // then the budget (3 timeouts: 1.5 s) stopped it after a few candidates
            assertThat(image).isEmpty();
            assertThat(requestsMatching("/bounds/budget/icon-.*")).isBetween(1, 5);
        }
    }
}
