package io.github.katarem.remhome.catalog.infrastructure.rest;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.temporaryRedirect;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static io.github.katarem.remhome.support.ResponseBodies.bodyOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.catalog.domain.AppIconSourceChanged;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Overriding an app icon (uploaded image, external URL, dashboard-icons name), and serving stored images. */
@HeaderModeIntegrationTest
@RecordApplicationEvents
class AppIconOverrideIT {

    private static final String APP_JSON = AdminApps.appJson("Jellyfin", "https://jellyfin.example.com");

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private ApplicationEvents events;

    private UUID appId;

    private final IconServerMock iconServer = IconServerMock.instance();

    @BeforeEach
    void createApp() {
        databaseCleaner.clean();
        iconServer.server().resetAll();
        appId = AdminApps.create(mockMvc, APP_JSON);
    }

    private void stubImage(String path, byte[] content) {
        iconServer
                .server()
                .stubFor(get(urlPathEqualTo(path)).willReturn(aResponse().withBody(content)));
    }

    private MvcTestResult useIconSource(String iconMode, String iconRef) {
        var response = mockMvc.put()
                .uri("/api/admin/apps/{id}", appId)
                .with(HeaderIdentity.admin())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Jellyfin", "url": "https://jellyfin.example.com", "iconMode": "%s", "iconRef": "%s"}
                        """.formatted(iconMode, iconRef))
                .exchange();
        assertThat(response).hasStatusOk();
        return response;
    }

    private @Nullable String currentImageUrl() {
        return imageUrlOf(mockMvc.get()
                .uri("/api/admin/apps/{id}", appId)
                .with(HeaderIdentity.admin())
                .exchange());
    }

    /** Waits until the icon image differs from {@code previousImageUrl} and returns the new one. */
    private String awaitNewImageUrl(@Nullable String previousImageUrl) {
        return Objects.requireNonNull(await().atMost(Duration.ofSeconds(5))
                .until(this::currentImageUrl, url -> url != null && !url.equals(previousImageUrl)));
    }

    private MvcTestResult upload(String fileName, byte[] content) {
        return mockMvc.put()
                .uri("/api/admin/apps/{id}/icon", appId)
                .multipart()
                .file(TestImages.file(fileName, content))
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();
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

    private static @Nullable String imageUrlOf(MvcTestResult response) {
        return JsonPath.read(bodyOf(response), "$.icon.imageUrl");
    }

    @Test
    void should_use_uploaded_png_as_icon_and_serve_the_same_bytes() {
        // when
        var response = upload("icon.png", TestImages.PNG);

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).bodyJson().extractingPath("$.icon.mode").isEqualTo("UPLOAD");
        assertThat(response).bodyJson().extractingPath("$.icon.ref").isNull();
        assertThat(response).bodyJson().extractingPath("$.icon.updatedAt").isNotNull();
        var imageUrl = imageUrlOf(response);
        assertThat(imageUrl).matches("api/images/[0-9a-f-]{36}");
        var image = getImage(imageUrl);
        assertThat(image).hasStatusOk();
        assertThat(image).hasContentType(MediaType.IMAGE_PNG);
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.PNG);
        assertThat(mockMvc.get().uri("/api/home").with(HeaderIdentity.user("guest")))
                .bodyJson()
                .extractingPath("$.apps[0].iconUrl")
                .isEqualTo(imageUrl);
    }

    @Test
    void should_serve_images_with_long_cache_and_sandboxing_headers() {
        // given
        var imageUrl = imageUrlOf(upload("icon.svg", TestImages.SVG));

        // when
        var image = getImage(imageUrl);

        // then
        assertThat(image).hasStatusOk();
        assertThat(image).hasContentType("image/svg+xml");
        assertThat(image)
                .headers()
                .hasValue(HttpHeaders.CACHE_CONTROL, "max-age=31536000, private, immutable")
                .hasValue("X-Content-Type-Options", "nosniff")
                .hasValue("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; sandbox");
        assertThat(image.getResponse().getHeaders("Content-Security-Policy")).hasSize(1);
        assertThat(image.getResponse().getHeader(HttpHeaders.ETAG)).matches("\"[0-9a-f]{64}\"");
    }

    @Test
    void should_answer_304_when_browser_already_has_the_image() {
        // given
        var imageUrl = imageUrlOf(upload("icon.png", TestImages.PNG));
        var etag = getImage(imageUrl).getResponse().getHeader(HttpHeaders.ETAG);

        // when
        var response = mockMvc.get()
                .uri("/" + imageUrl)
                .header(HttpHeaders.IF_NONE_MATCH, etag)
                .with(HeaderIdentity.user("guest"))
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.NOT_MODIFIED);
    }

    @Test
    void should_answer_415_when_file_is_not_an_image() {
        // when
        var text = upload("notes.txt", TestImages.TEXT);
        var htmlNamedPng = upload("icon.png", "<html><svg></svg></html>".getBytes());

        // then
        for (var response : new MvcTestResult[] {text, htmlNamedPng}) {
            assertThat(response).hasStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
            assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_answer_413_when_icon_is_larger_than_1_mb() {
        // when
        var tooLarge = upload("icon.png", TestImages.pngOfSize(1024 * 1024 + 1));
        var atLimit = upload("icon.png", TestImages.pngOfSize(1024 * 1024));

        // then
        assertThat(tooLarge).hasStatus(HttpStatus.CONTENT_TOO_LARGE);
        assertThat(tooLarge).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(atLimit).hasStatusOk();
    }

    @Test
    void should_answer_400_when_file_part_is_missing() {
        // when
        var response = mockMvc.put()
                .uri("/api/admin/apps/{id}/icon", appId)
                .multipart()
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void should_delete_previous_image_when_icon_is_replaced() {
        // given
        var firstUrl = imageUrlOf(upload("icon.png", TestImages.PNG));

        // when
        var secondUrl = imageUrlOf(upload("icon.gif", TestImages.GIF));

        // then
        assertThat(secondUrl).isNotEqualTo(firstUrl);
        assertThat(imageCount()).isEqualTo(1);
        assertThat(getImage(firstUrl)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(getImage(secondUrl)).hasContentType(MediaType.IMAGE_GIF);
    }

    @Test
    void should_keep_uploaded_icon_when_app_is_saved_with_upload_mode() {
        // given
        var imageUrl = imageUrlOf(upload("icon.png", TestImages.PNG));

        // when
        var response = mockMvc.put()
                .uri("/api/admin/apps/{id}", appId)
                .with(HeaderIdentity.admin())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(APP_JSON.replace("AUTO", "UPLOAD"))
                .exchange();

        // then
        assertThat(response).hasStatusOk();
        assertThat(imageUrlOf(response)).isEqualTo(imageUrl);
        assertThat(events.stream(AppIconSourceChanged.class).count()).isEqualTo(1);
    }

    @Test
    void should_answer_409_when_refreshing_an_uploaded_icon() {
        // given
        upload("icon.png", TestImages.PNG);

        // when
        var response = mockMvc.post()
                .uri("/api/admin/apps/{id}/icon/refresh", appId)
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.CONFLICT);
        assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void should_delete_icon_image_when_app_is_deleted() {
        // given
        upload("icon.png", TestImages.PNG);

        // when
        var response = mockMvc.delete()
                .uri("/api/admin/apps/{id}", appId)
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_answer_404_problem_when_image_does_not_exist() {
        // when
        var response = getImage("api/images/" + UUID.randomUUID());

        // then
        assertThat(response).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void should_require_authentication_to_get_images() {
        // given
        var imageUrl = imageUrlOf(upload("icon.png", TestImages.PNG));

        // when
        var response = mockMvc.get().uri("/" + imageUrl).exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void should_download_and_cache_icon_from_external_url_following_redirects_to_any_host() {
        // given
        iconServer
                .server()
                .stubFor(get(urlPathEqualTo("/external/jellyfin.png"))
                        .willReturn(temporaryRedirect(iconServer.urlOnOtherHost("/cdn/jellyfin.png"))));
        stubImage("/cdn/jellyfin.png", TestImages.PNG);

        // when
        var response = useIconSource("URL", iconServer.url("/external/jellyfin.png"));

        // then
        assertThat(response).bodyJson().extractingPath("$.icon.mode").isEqualTo("URL");
        var image = getImage(awaitNewImageUrl(null));
        assertThat(image).hasContentType(MediaType.IMAGE_PNG);
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.PNG);
    }

    @Test
    void should_download_and_cache_dashboard_icon_by_name() {
        // given
        stubImage(IconServerMock.dashboardIconPath("jellyseerr"), TestImages.GIF);

        // when
        var response = useIconSource("DASHBOARD_ICON", "jellyseerr");

        // then
        assertThat(response).bodyJson().extractingPath("$.icon.ref").isEqualTo("jellyseerr");
        var image = getImage(awaitNewImageUrl(null));
        assertThat(image).hasContentType(MediaType.IMAGE_GIF);
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.GIF);
    }

    @Test
    void should_replace_icons_of_every_mode_without_leaving_previous_images() {
        // given
        stubImage("/external/logo.png", TestImages.PNG);
        stubImage(IconServerMock.dashboardIconPath("jellyseerr"), TestImages.GIF);
        stubImage(IconServerMock.dashboardIconPath("emby"), TestImages.SVG);

        // when / then: external URL
        useIconSource("URL", iconServer.url("/external/logo.png"));
        var urlImage = awaitNewImageUrl(null);
        assertThat(imageCount()).isEqualTo(1);

        // when / then: dashboard-icons name
        useIconSource("DASHBOARD_ICON", "jellyseerr");
        var dashboardImage = awaitNewImageUrl(urlImage);
        assertThat(imageCount()).isEqualTo(1);
        assertThat(getImage(urlImage)).hasStatus(HttpStatus.NOT_FOUND);

        // when / then: upload
        var uploadedImage = imageUrlOf(upload("icon.png", TestImages.PNG));
        assertThat(imageCount()).isEqualTo(1);
        assertThat(getImage(dashboardImage)).hasStatus(HttpStatus.NOT_FOUND);

        // when / then: back to a dashboard-icons name
        useIconSource("DASHBOARD_ICON", "emby");
        var finalImage = awaitNewImageUrl(uploadedImage);
        assertThat(imageCount()).isEqualTo(1);
        assertThat(getImage(uploadedImage)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(getImage(finalImage)).hasContentType("image/svg+xml");
    }

    @Test
    void should_keep_previous_icon_when_new_source_cannot_be_downloaded() {
        // given
        stubImage(IconServerMock.dashboardIconPath("jellyseerr"), TestImages.GIF);
        useIconSource("DASHBOARD_ICON", "jellyseerr");
        var dashboardImage = awaitNewImageUrl(null);

        // when
        useIconSource("URL", iconServer.url("/external/missing.png"));

        // then
        await().atMost(Duration.ofSeconds(5))
                .until(() -> !iconServer
                        .server()
                        .findAll(getRequestedFor(urlPathEqualTo("/external/missing.png")))
                        .isEmpty());
        await().during(Duration.ofMillis(500))
                .atMost(Duration.ofSeconds(2))
                .until(() -> dashboardImage.equals(currentImageUrl()) && imageCount() == 1);
    }
}
