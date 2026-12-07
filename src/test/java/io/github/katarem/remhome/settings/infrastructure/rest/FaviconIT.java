package io.github.katarem.remhome.settings.infrastructure.rest;

import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderIdentity;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.TestImages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** The favicon at the stable URL {@code favicon}, declared by every page of the SPA. */
@HeaderModeIntegrationTest
class FaviconIT {

    private static final String SANDBOX_POLICY = "default-src 'none'; style-src 'unsafe-inline'; sandbox";

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    private void uploadFavicon(String fileName, byte[] content) {
        var response = mockMvc.put()
                .uri("/api/admin/settings/favicon")
                .multipart()
                .file(TestImages.file(fileName, content))
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();
        assertThat(response).hasStatusOk();
    }

    private MvcTestResult favicon() {
        return mockMvc.get().uri("/favicon").with(HeaderIdentity.user("guest")).exchange();
    }

    @Test
    void should_answer_404_without_caching_when_no_favicon_is_set() {
        // when
        var response = favicon();

        // then
        assertThat(response).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(response).headers().hasValue(HttpHeaders.CACHE_CONTROL, "no-cache");
        assertThat(response.getResponse().getContentAsByteArray()).isEmpty();
    }

    @Test
    void should_serve_favicon_with_revalidation_and_sandboxing_headers_when_it_is_set() {
        // given
        uploadFavicon("favicon.png", TestImages.PNG);

        // when
        var response = favicon();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).hasContentType("image/png");
        assertThat(response.getResponse().getContentAsByteArray()).isEqualTo(TestImages.PNG);
        assertThat(response.getResponse().getHeader(HttpHeaders.CACHE_CONTROL))
                .contains("no-cache")
                .doesNotContain("max-age")
                .doesNotContain("immutable");
        assertThat(response.getResponse().getHeader(HttpHeaders.ETAG)).matches("\"[0-9a-f]{64}\"");
        assertThat(response.getResponse().getHeaders("Content-Security-Policy")).containsExactly(SANDBOX_POLICY);
    }

    @Test
    void should_serve_ico_favicon_with_its_detected_content_type() {
        // given
        uploadFavicon("favicon.ico", TestImages.ICO);

        // when
        var response = favicon();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).hasContentType("image/x-icon");
        assertThat(response.getResponse().getContentAsByteArray()).isEqualTo(TestImages.ICO);
    }

    @Test
    void should_serve_svg_favicon_sandboxed() {
        // given
        uploadFavicon("favicon.svg", TestImages.SVG);

        // when
        var response = favicon();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).hasContentType("image/svg+xml");
        assertThat(response.getResponse().getHeaders("Content-Security-Policy")).containsExactly(SANDBOX_POLICY);
    }

    @Test
    void should_answer_304_when_browser_already_has_the_favicon() {
        // given
        uploadFavicon("favicon.png", TestImages.PNG);
        var etag = favicon().getResponse().getHeader(HttpHeaders.ETAG);

        // when
        var response = mockMvc.get()
                .uri("/favicon")
                .header(HttpHeaders.IF_NONE_MATCH, etag)
                .with(HeaderIdentity.user("guest"))
                .exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.NOT_MODIFIED);
        assertThat(response.getResponse().getContentAsByteArray()).isEmpty();
    }

    @Test
    void should_serve_the_new_favicon_when_it_is_replaced() {
        // given
        uploadFavicon("first.png", TestImages.PNG);
        var firstEtag = favicon().getResponse().getHeader(HttpHeaders.ETAG);

        // when
        uploadFavicon("second.gif", TestImages.GIF);
        var response = mockMvc.get()
                .uri("/favicon")
                .header(HttpHeaders.IF_NONE_MATCH, firstEtag)
                .with(HeaderIdentity.user("guest"))
                .exchange();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).hasContentType("image/gif");
        assertThat(response.getResponse().getContentAsByteArray()).isEqualTo(TestImages.GIF);
    }

    @Test
    void should_answer_404_when_favicon_is_removed() {
        // given
        uploadFavicon("favicon.png", TestImages.PNG);

        // when
        mockMvc.delete()
                .uri("/api/admin/settings/favicon")
                .with(HeaderIdentity.admin())
                .with(csrf())
                .exchange();

        // then
        assertThat(favicon()).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void should_require_authentication_for_favicon() {
        // given
        uploadFavicon("favicon.png", TestImages.PNG);

        // when
        var response = mockMvc.get().uri("/favicon").exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
