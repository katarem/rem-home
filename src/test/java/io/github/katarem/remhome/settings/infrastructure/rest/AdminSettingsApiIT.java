package io.github.katarem.remhome.settings.infrastructure.rest;

import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static io.github.katarem.remhome.support.ResponseBodies.bodyOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderIdentity;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.TestImages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Welcome message (at most 500 characters) and wallpaper (at most 10 MB), as shown on the home, and favicon (at most
 * 1 MB).
 */
@HeaderModeIntegrationTest
class AdminSettingsApiIT {

    private static final int ONE_MB = 1024 * 1024;
    private static final int TEN_MB = 10 * ONE_MB;

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    private MvcTestResult updateSettings(String json) {
        return mockMvc.put()
                .uri("/api/admin/settings")
                .with(HeaderIdentity.admin())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    private MvcTestResult uploadWallpaper(String fileName, byte[] content) {
        return mockMvc.put()
                .uri("/api/admin/settings/wallpaper")
                .multipart()
                .file(TestImages.file(fileName, content))
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();
    }

    private MvcTestResult uploadFavicon(String fileName, byte[] content) {
        return mockMvc.put()
                .uri("/api/admin/settings/favicon")
                .multipart()
                .file(TestImages.file(fileName, content))
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();
    }

    private MvcTestResult deleteFavicon() {
        return mockMvc.delete()
                .uri("/api/admin/settings/favicon")
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();
    }

    private MvcTestResult settings() {
        return mockMvc.get()
                .uri("/api/admin/settings")
                .with(HeaderIdentity.admin())
                .exchange();
    }

    private MvcTestResult home() {
        return mockMvc.get().uri("/api/home").with(HeaderIdentity.user("guest")).exchange();
    }

    private long imageCount() {
        return jdbcClient.sql("select count(*) from images").query(Long.class).single();
    }

    @Test
    void should_return_empty_settings_by_default() {
        // when
        var response = mockMvc.get()
                .uri("/api/admin/settings")
                .with(HeaderIdentity.admin())
                .exchange();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).bodyJson().isStrictlyEqualTo("""
                {"welcomeMessage": "", "wallpaperUrl": null, "faviconUrl": null}
                """);
    }

    @Test
    void should_update_welcome_message_and_show_it_on_the_home() {
        // when
        var response = updateSettings("{\"welcomeMessage\": \"Welcome home, {name}!\"}");

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).bodyJson().extractingPath("$.welcomeMessage").isEqualTo("Welcome home, {name}!");
        assertThat(home()).bodyJson().extractingPath("$.welcomeMessage").isEqualTo("Welcome home, {name}!");
    }

    @Test
    void should_accept_welcome_message_of_500_characters() {
        // when
        var response = updateSettings("{\"welcomeMessage\": \"%s\"}".formatted("a".repeat(500)));

        // then
        assertThat(response).hasStatusOk();
    }

    @Test
    void should_answer_400_problem_when_welcome_message_is_too_long_or_missing() {
        // when
        var tooLong = updateSettings("{\"welcomeMessage\": \"%s\"}".formatted("a".repeat(501)));
        var missing = updateSettings("{}");

        // then
        for (var response : new MvcTestResult[] {tooLong, missing}) {
            assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
            assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
            assertThat(response).bodyJson().extractingPath("$.errors[0].field").isEqualTo("welcomeMessage");
        }
    }

    @Test
    void should_set_wallpaper_and_show_it_on_the_home() {
        // when
        var response = uploadWallpaper("wallpaper.png", TestImages.PNG);

        // then
        assertThat(response).hasStatusOk();
        String wallpaperUrl = JsonPath.read(bodyOf(response), "$.wallpaperUrl");
        assertThat(wallpaperUrl).matches("api/images/[0-9a-f-]{36}");
        assertThat(home()).bodyJson().extractingPath("$.wallpaperUrl").isEqualTo(wallpaperUrl);
        var image = mockMvc.get()
                .uri("/" + wallpaperUrl)
                .with(HeaderIdentity.user("guest"))
                .exchange();
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.PNG);
    }

    @Test
    void should_accept_wallpaper_of_10_mb_and_reject_larger_ones_with_413() {
        // when
        var atLimit = uploadWallpaper("wallpaper.png", TestImages.pngOfSize(TEN_MB));
        var tooLarge = uploadWallpaper("wallpaper.png", TestImages.pngOfSize(TEN_MB + 1));

        // then
        assertThat(atLimit).hasStatusOk();
        assertThat(tooLarge).hasStatus(HttpStatus.CONTENT_TOO_LARGE);
        assertThat(tooLarge).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void should_answer_415_when_wallpaper_is_not_an_image() {
        // when
        var response = uploadWallpaper("wallpaper.txt", TestImages.TEXT);

        // then
        assertThat(response).hasStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_delete_previous_wallpaper_when_it_is_replaced() {
        // given
        uploadWallpaper("first.png", TestImages.PNG);

        // when
        uploadWallpaper("second.gif", TestImages.GIF);

        // then
        assertThat(imageCount()).isEqualTo(1);
    }

    @Test
    void should_remove_wallpaper_and_its_image() {
        // given
        uploadWallpaper("wallpaper.png", TestImages.PNG);

        // when
        var response = mockMvc.delete()
                .uri("/api/admin/settings/wallpaper")
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(home()).bodyJson().extractingPath("$.wallpaperUrl").isNull();
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_keep_welcome_message_when_wallpaper_changes() {
        // given
        updateSettings("{\"welcomeMessage\": \"Hello\"}");

        // when
        uploadWallpaper("wallpaper.png", TestImages.PNG);

        // then
        assertThat(home()).bodyJson().extractingPath("$.welcomeMessage").isEqualTo("Hello");
    }

    @Test
    void should_set_favicon_and_serve_its_image() {
        // when
        var response = uploadFavicon("favicon.png", TestImages.PNG);

        // then
        assertThat(response).hasStatusOk();
        String faviconUrl = JsonPath.read(bodyOf(response), "$.faviconUrl");
        assertThat(faviconUrl).matches("api/images/[0-9a-f-]{36}");
        assertThat(settings()).bodyJson().extractingPath("$.faviconUrl").isEqualTo(faviconUrl);
        var image = mockMvc.get()
                .uri("/" + faviconUrl)
                .with(HeaderIdentity.user("guest"))
                .exchange();
        assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestImages.PNG);
    }

    @Test
    void should_accept_favicon_of_1_mb_and_reject_larger_ones_with_413() {
        // when
        var atLimit = uploadFavicon("favicon.png", TestImages.pngOfSize(ONE_MB));
        var tooLarge = uploadFavicon("favicon.png", TestImages.pngOfSize(ONE_MB + 1));

        // then
        assertThat(atLimit).hasStatusOk();
        assertThat(tooLarge).hasStatus(HttpStatus.CONTENT_TOO_LARGE);
        assertThat(tooLarge).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void should_answer_415_when_favicon_is_not_an_image() {
        // when
        var response = uploadFavicon("favicon.txt", TestImages.TEXT);

        // then
        assertThat(response).hasStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(response).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_delete_previous_favicon_when_it_is_replaced() {
        // given
        uploadFavicon("first.png", TestImages.PNG);

        // when
        var response = uploadFavicon("second.ico", TestImages.ICO);

        // then
        assertThat(response).hasStatusOk();
        assertThat(imageCount()).isEqualTo(1);
    }

    @Test
    void should_remove_favicon_and_its_image() {
        // given
        uploadFavicon("favicon.png", TestImages.PNG);

        // when
        var response = deleteFavicon();

        // then
        assertThat(response).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(settings()).bodyJson().extractingPath("$.faviconUrl").isNull();
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_keep_wallpaper_and_welcome_message_when_favicon_changes() {
        // given
        updateSettings("{\"welcomeMessage\": \"Hello\"}");
        String wallpaperUrl = JsonPath.read(bodyOf(uploadWallpaper("wallpaper.png", TestImages.PNG)), "$.wallpaperUrl");

        // when
        var uploaded = uploadFavicon("favicon.png", TestImages.GIF);
        var removed = deleteFavicon();

        // then
        assertThat(uploaded).bodyJson().extractingPath("$.wallpaperUrl").isEqualTo(wallpaperUrl);
        assertThat(removed).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(settings()).bodyJson().isStrictlyEqualTo("""
                {"welcomeMessage": "Hello", "wallpaperUrl": "%s", "faviconUrl": null}
                """.formatted(wallpaperUrl));
        assertThat(imageCount()).isEqualTo(1);
    }

    @Test
    void should_keep_favicon_when_wallpaper_changes() {
        // given
        String faviconUrl = JsonPath.read(bodyOf(uploadFavicon("favicon.png", TestImages.PNG)), "$.faviconUrl");

        // when
        var uploaded = uploadWallpaper("wallpaper.gif", TestImages.GIF);
        mockMvc.delete()
                .uri("/api/admin/settings/wallpaper")
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        assertThat(uploaded).bodyJson().extractingPath("$.faviconUrl").isEqualTo(faviconUrl);
        assertThat(settings()).bodyJson().extractingPath("$.faviconUrl").isEqualTo(faviconUrl);
        assertThat(imageCount()).isEqualTo(1);
    }
}
