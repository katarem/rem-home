package io.github.katarem.remhome.catalog.infrastructure.rest;

import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static io.github.katarem.remhome.support.ResponseBodies.bodyOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.catalog.domain.AppIconSourceChanged;
import io.github.katarem.remhome.support.AdminApps;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderIdentity;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.TestImages;
import java.util.UUID;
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

/** Overriding an app icon with an uploaded image, and serving stored images. */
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

    @BeforeEach
    void createApp() {
        databaseCleaner.clean();
        appId = AdminApps.create(mockMvc, APP_JSON);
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

    private static String imageUrlOf(MvcTestResult response) {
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
}
