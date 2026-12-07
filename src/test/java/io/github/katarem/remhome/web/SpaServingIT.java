package io.github.katarem.remhome.web;

import static io.github.katarem.remhome.support.ResponseBodies.bodyOf;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderIdentity;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.PostgresTestcontainersConfiguration;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.NestedTestConfiguration.EnclosingConfiguration;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** The SPA packaged in the jar (frontend/dist, copied to static/ by the build) is served with a server-side base path. */
class SpaServingIT {

    /** Name of a content-hashed asset produced by the frontend build, for example {@code assets/index-AbC123.js}. */
    static String builtAssetPath() throws IOException {
        var assets = new PathMatchingResourcePatternResolver().getResources("classpath:/static/assets/*.js");
        assertThat(assets)
                .as("the frontend build output must be on the classpath")
                .isNotEmpty();
        return "assets/" + assets[0].getFilename();
    }

    /** Served at the root, behind a trusted proxy or directly. */
    @Nested
    @HeaderModeIntegrationTest
    class AtRoot {

        @Autowired
        private MockMvcTester mockMvc;

        private MvcTestResult page(String path) {
            return mockMvc.get()
                    .uri(path)
                    .accept(MediaType.TEXT_HTML)
                    .with(HeaderIdentity.user("alice"))
                    .exchange();
        }

        @Test
        void should_serve_index_with_root_base_path_and_no_cache() {
            // when
            var response = page("/");

            // then
            assertThat(response).hasStatusOk();
            assertThat(response).hasContentTypeCompatibleWith(MediaType.TEXT_HTML);
            assertThat(response).headers().hasValue(HttpHeaders.CACHE_CONTROL, "no-cache");
            var html = bodyOf(response);
            assertThat(html).contains("<base href=\"/\" />").doesNotContain(SpaController.BASE_PATH_PLACEHOLDER);
            assertThat(html).contains("<div id=\"root\"></div>");
        }

        @Test
        void should_link_favicon_and_load_theme_script_before_app_when_index_is_served() {
            // when
            var html = bodyOf(page("/"));

            // then
            assertThat(html)
                    .contains("<link rel=\"icon\" href=\"favicon\"")
                    .doesNotContainPattern("<(script|link)[^>]*vite-ignore");
            assertThat(html).containsPattern("<script src=\"theme\\.js\"\\s*></script>");
            assertThat(html.indexOf("src=\"theme.js\"")).isLessThan(html.indexOf("type=\"module\""));
        }

        @Test
        void should_revalidate_theme_script_on_every_load() {
            // when
            var response = mockMvc.get()
                    .uri("/theme.js")
                    .with(HeaderIdentity.user("alice"))
                    .exchange();

            // then
            assertThat(response).hasStatusOk();
            assertThat(response).hasContentTypeCompatibleWith("text/javascript");
            assertThat(response).headers().hasValue(HttpHeaders.CACHE_CONTROL, "no-cache");
        }

        @Test
        void should_serve_index_for_client_side_routes_when_deep_linked() {
            // when / then
            for (var path :
                    new String[] {"/admin", "/admin/apps", "/admin/apps/new", "/admin/settings", "/index.html"}) {
                var response = page(path);
                assertThat(response).as(path).hasStatusOk();
                assertThat(bodyOf(response)).as(path).contains("<base href=\"/\" />");
            }
        }

        @Test
        void should_use_forwarded_prefix_as_base_path_when_proxy_is_trusted() {
            // when
            var trusted = mockMvc.get()
                    .uri("/admin/apps")
                    .header("X-Forwarded-Prefix", "/home")
                    .with(HeaderIdentity.user("alice"))
                    .exchange();
            var untrusted = mockMvc.get()
                    .uri("/admin/apps")
                    .header("X-Forwarded-Prefix", "/evil")
                    .header("Remote-User", "alice")
                    .with(request -> {
                        request.setRemoteAddr("203.0.113.7");
                        return request;
                    })
                    .exchange();

            // then
            assertThat(bodyOf(trusted)).contains("<base href=\"/home/\" />");
            assertThat(untrusted).hasStatus(HttpStatus.UNAUTHORIZED);
        }

        @Test
        void should_escape_base_path_when_it_contains_html() {
            // when
            var response = mockMvc.get()
                    .uri("/")
                    .header("X-Forwarded-Prefix", "/a\"><script>")
                    .with(HeaderIdentity.user("alice"))
                    .exchange();

            // then
            assertThat(bodyOf(response)).doesNotContain("<script>").contains("&quot;&gt;&lt;script&gt;");
        }

        @Test
        void should_cache_hashed_assets_for_a_year() throws IOException {
            // when
            var response = mockMvc.get()
                    .uri("/" + builtAssetPath())
                    .with(HeaderIdentity.user("alice"))
                    .exchange();

            // then
            assertThat(response).hasStatusOk();
            assertThat(response).headers().hasValue(HttpHeaders.CACHE_CONTROL, "max-age=31536000, immutable");
        }

        @Test
        void should_require_authentication_for_the_spa() {
            // when
            var response = mockMvc.get().uri("/").accept(MediaType.TEXT_HTML).exchange();

            // then
            assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
        }
    }

    /** A real server with {@code server.servlet.context-path=/home}, as with SERVER_SERVLET_CONTEXT_PATH. */
    @Nested
    @NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
    @SpringBootTest(
            webEnvironment = WebEnvironment.RANDOM_PORT,
            properties = {
                "server.servlet.context-path=/home",
                "rem-home.auth.mode=header",
                "rem-home.logout-url=" + HeaderModeIntegrationTest.LOGOUT_URL
            })
    @Import({PostgresTestcontainersConfiguration.class, DatabaseCleaner.class})
    class UnderSubPath {

        private final HttpClient httpClient = HttpClient.newHttpClient();

        @LocalServerPort
        private int port;

        @Autowired
        private DatabaseCleaner databaseCleaner;

        @BeforeEach
        void cleanDatabase() {
            databaseCleaner.clean();
        }

        private HttpResponse<String> get(String path) throws IOException, InterruptedException {
            return get(path, MediaType.TEXT_HTML_VALUE);
        }

        private HttpResponse<String> get(String path, String accept) throws IOException, InterruptedException {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                    .header("Remote-User", "alice")
                    .header(HttpHeaders.ACCEPT, accept)
                    .build();
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        }

        @Test
        void should_serve_spa_and_deep_links_with_sub_path_base() throws Exception {
            // when / then
            for (var path : new String[] {"/home/", "/home/admin/apps", "/home/admin/apps/new"}) {
                var response = get(path);
                assertThat(response.statusCode()).as(path).isEqualTo(200);
                assertThat(response.body()).as(path).contains("<base href=\"/home/\" />");
            }
        }

        @Test
        void should_serve_assets_and_api_under_sub_path() throws Exception {
            // when
            var asset = get("/home/" + builtAssetPath(), "*/*");
            var me = get("/home/api/me", MediaType.APPLICATION_JSON_VALUE);
            var outsideSubPath = get("/api/me", MediaType.APPLICATION_JSON_VALUE);

            // then
            assertThat(asset.statusCode()).isEqualTo(200);
            assertThat(asset.headers().firstValue(HttpHeaders.CACHE_CONTROL)).contains("max-age=31536000, immutable");
            assertThat(me.statusCode()).isEqualTo(200);
            assertThat(outsideSubPath.statusCode()).isEqualTo(404);
        }

        @Test
        void should_serve_theme_script_and_favicon_under_sub_path() throws Exception {
            // when
            var themeScript = get("/home/theme.js", "*/*");
            var favicon = get("/home/favicon", "image/*");

            // then
            assertThat(themeScript.statusCode()).isEqualTo(200);
            assertThat(themeScript.headers().firstValue(HttpHeaders.CACHE_CONTROL))
                    .contains("no-cache");
            // No favicon is configured: the endpoint is reached under the sub-path and answers 404.
            assertThat(favicon.statusCode()).isEqualTo(404);
        }
    }
}
