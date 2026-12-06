package io.github.katarem.remhome.catalog.infrastructure.icon;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Finds the icons a web page declares, best first: {@code <link rel="icon">}, {@code <link rel="apple-touch-icon">}
 * and the {@code icons} of its web app manifest, ordered by SVG (scalable) first and then by largest declared size,
 * and finally the conventional {@code /favicon.ico}. The page is third-party content, so at most
 * {@value #MAX_REQUESTS} URLs come out of it, the manifest included: a page with thousands of links cannot keep the
 * discovery busy.
 */
final class IconCandidateExtractor {

    /** Requests one page may cause: its manifest plus the icon candidates, {@code /favicon.ico} included. */
    static final int MAX_REQUESTS = 10;

    /** Apple touch icons are 180x180 unless they declare another size. */
    static final int APPLE_TOUCH_ICON_DEFAULT_SIZE = 180;

    private static final Set<String> ICON_RELS = Set.of("icon", "apple-touch-icon", "apple-touch-icon-precomposed");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern SIZE = Pattern.compile("(\\d{1,5})[xX](\\d{1,5})");
    private static final String SVG_MEDIA_TYPE = "image/svg+xml";
    private static final Comparator<Candidate> BEST_FIRST = Comparator.comparing(Candidate::scalable)
            .thenComparingInt(Candidate::size)
            .reversed();

    private final JsonMapper jsonMapper = JsonMapper.shared();

    /**
     * @param html the page content (only its {@code <link>} elements are read)
     * @param pageUri the final URL of the page, against which relative references are resolved
     * @param manifestLoader downloads the web app manifest; empty when it cannot be obtained
     * @return absolute http(s) icon URLs, best first and without duplicates, ending with {@code /favicon.ico}; at most
     *     {@value #MAX_REQUESTS} minus one when a manifest was requested
     */
    List<URI> candidates(String html, URI pageUri, Function<URI, Optional<String>> manifestLoader) {
        var document = Jsoup.parse(html, pageUri.toString());
        var candidates = new ArrayList<Candidate>();
        URI manifestUri = null;
        for (var link : document.select("link[rel][href]")) {
            var rels = relsOf(link);
            // An empty reference would resolve to the page itself.
            var href = link.attr("href").isBlank() ? Optional.<URI>empty() : httpUri(link.absUrl("href"));
            if (href.isEmpty()) {
                continue;
            }
            if (rels.contains("manifest") && manifestUri == null) {
                manifestUri = href.get();
            }
            if (rels.stream().anyMatch(ICON_RELS::contains)) {
                var defaultSize = rels.contains("icon") ? 0 : APPLE_TOUCH_ICON_DEFAULT_SIZE;
                candidates.add(Candidate.of(href.get(), link.attr("type"), link.attr("sizes"), defaultSize));
            }
        }
        if (manifestUri != null) {
            var manifest = manifestUri;
            manifestLoader.apply(manifest).ifPresent(json -> candidates.addAll(manifestIcons(json, manifest)));
        }
        candidates.sort(BEST_FIRST);
        var maxCandidates = MAX_REQUESTS - (manifestUri == null ? 0 : 1);
        var ordered = new LinkedHashSet<URI>();
        candidates.stream()
                .map(Candidate::uri)
                .distinct()
                // One place is kept for /favicon.ico, the conventional fallback.
                .limit(maxCandidates - 1L)
                .forEach(ordered::add);
        ordered.add(pageUri.resolve("/favicon.ico"));
        return List.copyOf(ordered);
    }

    private List<Candidate> manifestIcons(String json, URI manifestUri) {
        JsonNode manifest;
        try {
            manifest = jsonMapper.readTree(json);
        } catch (JacksonException invalidManifest) {
            return List.of();
        }
        var icons = new ArrayList<Candidate>();
        for (var icon : manifest.path("icons").values()) {
            var purposes = tokens(icon.path("purpose").asString(""));
            // Monochrome icons are single-color silhouettes meant to be tinted by the system.
            if (purposes.equals(Set.of("monochrome"))) {
                continue;
            }
            resolve(manifestUri, icon.path("src").asString(""))
                    .ifPresent(src -> icons.add(Candidate.of(
                            src,
                            icon.path("type").asString(""),
                            icon.path("sizes").asString(""),
                            0)));
        }
        return icons;
    }

    private static Set<String> relsOf(Element link) {
        return tokens(link.attr("rel"));
    }

    private static Set<String> tokens(String value) {
        return Arrays.stream(WHITESPACE.split(value.strip().toLowerCase(Locale.ROOT)))
                .filter(token -> !token.isEmpty())
                .collect(Collectors.toSet());
    }

    private static Optional<URI> resolve(URI base, String reference) {
        if (reference.isBlank()) {
            return Optional.empty();
        }
        try {
            return httpUri(base.resolve(reference.strip()).toString());
        } catch (IllegalArgumentException invalidReference) {
            return Optional.empty();
        }
    }

    private static Optional<URI> httpUri(String value) {
        if (!(value.startsWith("http://") || value.startsWith("https://"))) {
            return Optional.empty();
        }
        try {
            var uri = URI.create(value);
            return uri.getRawAuthority() == null ? Optional.empty() : Optional.of(uri);
        } catch (IllegalArgumentException invalidUri) {
            return Optional.empty();
        }
    }

    /**
     * @param scalable an SVG icon, which looks sharp at any size
     * @param size the largest declared width, or the default size of its kind
     */
    private record Candidate(URI uri, boolean scalable, int size) {

        static Candidate of(URI uri, String type, String sizes, int defaultSize) {
            var sizeTokens = tokens(sizes);
            var scalable = SVG_MEDIA_TYPE.equalsIgnoreCase(type.strip())
                    || sizeTokens.contains("any")
                    || uri.getPath().toLowerCase(Locale.ROOT).endsWith(".svg");
            var largest = sizeTokens.stream()
                    .map(SIZE::matcher)
                    .filter(Matcher::matches)
                    .mapToInt(matcher -> Integer.parseInt(matcher.group(1)))
                    .max()
                    .orElse(defaultSize);
            return new Candidate(uri, scalable, largest);
        }
    }
}
