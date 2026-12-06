package io.github.katarem.remhome.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.github.katarem.remhome.support.AdminApps;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.HeaderModeServerIntegrationTest;
import io.github.katarem.remhome.support.ServerHttp;
import io.github.katarem.remhome.support.TestImages;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Upload limits as a browser meets them, on the real server: an image above the limit is answered with a 413 problem
 * the SPA can show ("The image is larger than ..."), never with a dropped connection, whatever the size sent.
 */
@HeaderModeServerIntegrationTest
class UploadLimitsServerIT {

    private static final int MB = 1024 * 1024;
    private static final Map<String, String> ADMIN =
            Map.of("Remote-User", "root", "Remote-Groups", HeaderModeIntegrationTest.ADMIN_GROUP);

    @LocalServerPort
    private int port;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private JdbcClient jdbcClient;

    private ServerHttp http;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        http = new ServerHttp(port);
    }

    private HttpResponse<String> uploadWallpaper(byte[] content) throws Exception {
        return http.putMultipartFile("/api/admin/settings/wallpaper", "wallpaper.png", content, ADMIN);
    }

    private long imageCount() {
        return jdbcClient.sql("select count(*) from images").query(Long.class).single();
    }

    private static void assertContentTooLargeProblem(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(413);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(contentType -> assertThat(MediaType.parseMediaType(contentType))
                        .isEqualTo(MediaType.APPLICATION_PROBLEM_JSON));
        assertThat((Integer) JsonPath.read(response.body(), "$.status")).isEqualTo(413);
    }

    @Test
    void should_store_wallpaper_of_exactly_10_mb_when_uploaded_over_http() throws Exception {
        // when
        var response = uploadWallpaper(TestImages.pngOfSize(10 * MB));

        // then
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(response.body(), "$.wallpaperUrl")).startsWith("api/images/");
        assertThat(imageCount()).isEqualTo(1);
    }

    @ParameterizedTest(name = "{0} bytes")
    @ValueSource(ints = {10 * MB + 1, 12 * MB, 25 * MB})
    void should_answer_413_problem_when_wallpaper_above_10_mb_is_uploaded_over_http(int size) throws Exception {
        // when
        var response = uploadWallpaper(TestImages.pngOfSize(size));

        // then
        assertContentTooLargeProblem(response);
        assertThat(imageCount()).isZero();
    }

    @Test
    void should_answer_413_problem_when_icon_above_1_mb_is_uploaded_over_http() throws Exception {
        // given
        var created =
                http.postJson("/api/admin/apps", AdminApps.appJson("Jellyfin", "https://jellyfin.example.com"), ADMIN);
        assertThat(created.statusCode()).isEqualTo(201);
        String id = JsonPath.read(created.body(), "$.id");

        // when
        var response = http.putMultipartFile(
                "/api/admin/apps/" + id + "/icon", "icon.png", TestImages.pngOfSize(3 * MB), ADMIN);

        // then
        assertContentTooLargeProblem(response);
        assertThat(imageCount()).isZero();
    }
}
