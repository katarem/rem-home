package io.github.katarem.remhome.catalog.infrastructure.icon;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class IconCandidateExtractorTest {

    private static final URI PAGE = URI.create("https://sonarr.example.com/app/");
    private static final Function<URI, Optional<String>> NO_MANIFEST = uri -> Optional.empty();

    private final IconCandidateExtractor extractor = new IconCandidateExtractor();

    private static String page(String head) {
        return "<!doctype html><html><head><title>App</title>" + head + "</head><body>Hello</body></html>";
    }

    private static List<String> asStrings(List<URI> uris) {
        return uris.stream().map(URI::toString).toList();
    }

    @Test
    void should_order_svg_first_then_largest_size_then_favicon_ico() {
        // given
        var html = page("""
                <link rel="icon" href="/favicon-32.png" sizes="32x32" type="image/png">
                <link rel="apple-touch-icon" href="touch.png">
                <link rel="icon" href="/favicon-192.png" sizes="192x192">
                <link rel="icon" href="/logo.svg" type="image/svg+xml">
                """);

        // when
        var candidates = extractor.candidates(html, PAGE, NO_MANIFEST);

        // then
        assertThat(asStrings(candidates))
                .containsExactly(
                        "https://sonarr.example.com/logo.svg",
                        "https://sonarr.example.com/favicon-192.png",
                        "https://sonarr.example.com/app/touch.png",
                        "https://sonarr.example.com/favicon-32.png",
                        "https://sonarr.example.com/favicon.ico");
    }

    @Test
    void should_include_manifest_icons_resolved_against_the_manifest_url() {
        // given
        var html = page("""
                <link rel="manifest" href="/static/site.webmanifest">
                <link rel="shortcut icon" href="/favicon-16.png" sizes="16x16">
                """);
        var manifest = """
                {"name": "Sonarr", "icons": [
                  {"src": "icons/192.png", "sizes": "192x192", "type": "image/png"},
                  {"src": "icons/512.png", "sizes": "256x256 512x512", "type": "image/png", "purpose": "any maskable"},
                  {"src": "icons/mono.png", "sizes": "1024x1024", "purpose": "monochrome"}
                ]}
                """;
        var requestedManifests = new ArrayList<URI>();

        // when
        var candidates = extractor.candidates(html, PAGE, uri -> {
            requestedManifests.add(uri);
            return Optional.of(manifest);
        });

        // then
        assertThat(requestedManifests)
                .containsExactly(URI.create("https://sonarr.example.com/static/site.webmanifest"));
        assertThat(asStrings(candidates))
                .containsExactly(
                        "https://sonarr.example.com/static/icons/512.png",
                        "https://sonarr.example.com/static/icons/192.png",
                        "https://sonarr.example.com/favicon-16.png",
                        "https://sonarr.example.com/favicon.ico");
    }

    @Test
    void should_treat_sizes_any_and_svg_paths_as_scalable() {
        // given
        var html = page("""
                <link rel="icon" href="/big.png" sizes="512x512">
                <link rel="icon" href="/vector" sizes="any">
                <link rel="icon" href="/Logo.SVG">
                """);

        // when
        var candidates = extractor.candidates(html, PAGE, NO_MANIFEST);

        // then
        assertThat(asStrings(candidates))
                .containsExactly(
                        "https://sonarr.example.com/vector",
                        "https://sonarr.example.com/Logo.SVG",
                        "https://sonarr.example.com/big.png",
                        "https://sonarr.example.com/favicon.ico");
    }

    @Test
    void should_ignore_non_http_references_mask_icons_and_other_links() {
        // given
        var html = page("""
                <link rel="stylesheet" href="/style.css">
                <link rel="mask-icon" href="/mask.svg" color="#000">
                <link rel="icon" href="data:image/png;base64,iVBORw0KGgo=">
                <link rel="icon" href="javascript:alert(1)">
                <link rel="icon" href="ftp://files.example.com/icon.png">
                <link rel="icon" href="">
                """);

        // when
        var candidates = extractor.candidates(html, PAGE, NO_MANIFEST);

        // then
        assertThat(asStrings(candidates)).containsExactly("https://sonarr.example.com/favicon.ico");
    }

    @Test
    void should_resolve_relative_references_against_the_base_element_and_remove_duplicates() {
        // given
        var html = page("""
                <base href="https://cdn.example.com/assets/">
                <link rel="icon" href="icon.png" sizes="64x64">
                <link rel="apple-touch-icon" href="https://cdn.example.com/assets/icon.png">
                <link rel="icon" href="https://sonarr.example.com/favicon.ico">
                """);

        // when
        var candidates = extractor.candidates(html, PAGE, NO_MANIFEST);

        // then
        assertThat(asStrings(candidates))
                .containsExactly("https://cdn.example.com/assets/icon.png", "https://sonarr.example.com/favicon.ico");
    }

    @Test
    void should_fall_back_to_link_icons_when_manifest_is_invalid_or_missing() {
        // given
        var html = page("""
                <link rel="manifest" href="/manifest.json">
                <link rel="icon" href="/icon.png">
                """);
        var manifests = Map.of(
                "not json", Optional.of("<html>login</html>"),
                "no icons", Optional.of("{\"name\": \"App\", \"icons\": \"none\"}"),
                "unavailable", Optional.<String>empty());

        for (var manifest : manifests.values()) {
            // when
            var candidates = extractor.candidates(html, PAGE, uri -> manifest);

            // then
            assertThat(asStrings(candidates))
                    .containsExactly("https://sonarr.example.com/icon.png", "https://sonarr.example.com/favicon.ico");
        }
    }

    @Test
    void should_only_propose_favicon_ico_when_page_declares_no_icon() {
        // when
        var candidates = extractor.candidates("not even html", URI.create("http://192.168.1.10:8989"), NO_MANIFEST);

        // then
        assertThat(asStrings(candidates)).containsExactly("http://192.168.1.10:8989/favicon.ico");
    }

    @Test
    void should_keep_best_candidates_and_favicon_ico_within_request_limit_when_page_declares_many_icons() {
        // given
        var links = new StringBuilder("<link rel=\"manifest\" href=\"/manifest.json\">");
        for (var size = 1; size <= 500; size++) {
            links.append("<link rel=\"icon\" href=\"/icon-%d.png\" sizes=\"%dx%d\">".formatted(size, size, size));
        }
        var manifestIcons = new StringBuilder("{\"icons\": [");
        for (var index = 0; index < 500; index++) {
            manifestIcons.append(index == 0 ? "" : ",").append("{\"src\": \"/m-%d.png\"}".formatted(index));
        }
        manifestIcons.append("]}");

        // when
        var candidates =
                extractor.candidates(page(links.toString()), PAGE, uri -> Optional.of(manifestIcons.toString()));

        // then the manifest was one request, so the candidates take the rest of the limit
        assertThat(candidates).hasSize(IconCandidateExtractor.MAX_REQUESTS - 1);
        assertThat(asStrings(candidates))
                .startsWith("https://sonarr.example.com/icon-500.png", "https://sonarr.example.com/icon-499.png")
                .endsWith("https://sonarr.example.com/favicon.ico");
    }

    @Test
    void should_use_whole_request_limit_for_candidates_when_page_has_no_manifest() {
        // given
        var links = new StringBuilder();
        for (var size = 1; size <= 50; size++) {
            links.append("<link rel=\"icon\" href=\"/icon-%d.png\" sizes=\"%dx%d\">".formatted(size, size, size));
        }

        // when
        var candidates = extractor.candidates(page(links.toString()), PAGE, NO_MANIFEST);

        // then
        assertThat(candidates).hasSize(IconCandidateExtractor.MAX_REQUESTS);
        assertThat(asStrings(candidates)).endsWith("https://sonarr.example.com/favicon.ico");
    }
}
