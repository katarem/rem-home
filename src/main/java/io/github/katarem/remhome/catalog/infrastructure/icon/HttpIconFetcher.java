package io.github.katarem.remhome.catalog.infrastructure.icon;

import io.github.katarem.remhome.RemHomeApplication;
import io.github.katarem.remhome.catalog.application.IconFetcher;
import io.github.katarem.remhome.catalog.domain.AppUrl;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageTooLargeException;
import io.github.katarem.remhome.media.domain.InvalidImageException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Downloads icons with the JDK HTTP client. Administrators define the app and image URLs, and reaching internal
 * services is the point of a homelab launcher, so those are not restricted by address. Every download is bounded
 * instead: http(s) only, a timeout for each exchange, a time budget of {@value #TIME_BUDGET_TIMEOUTS} timeouts for the
 * whole fetch, at most {@code rem-home.icons.max-bytes} read, at most {@value #MAX_REDIRECTS} redirects followed by
 * hand, and images accepted by their content (magic bytes), never by their headers.
 *
 * <p>The icon and manifest URLs found on an app page are not chosen by an administrator: the page may be an external
 * site or a compromised app. They are limited to {@value IconCandidateExtractor#MAX_REQUESTS} requests, and those on
 * another host than the page are only fetched when the host resolves to public addresses only (see
 * {@link PublicAddresses}), so a page cannot make rem-home send requests into the homelab network.
 */
@Component
class HttpIconFetcher implements IconFetcher, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(HttpIconFetcher.class);

    static final int MAX_REDIRECTS = 5;

    /** Time allowed for one fetch (a whole icon discovery, or one image), in multiples of the request timeout. */
    static final int TIME_BUDGET_TIMEOUTS = 3;

    private static final String PAGE_ACCEPT = "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8";
    private static final String MANIFEST_ACCEPT = "application/manifest+json,application/json;q=0.9,*/*;q=0.8";
    private static final String IMAGE_ACCEPT = "image/svg+xml,image/png,image/*;q=0.9,*/*;q=0.5";

    private final HttpClient httpClient;
    private final RestClient restClient;
    private final IconCandidateExtractor extractor = new IconCandidateExtractor();
    private final String dashboardIconsBaseUrl;
    private final int maxBytes;
    private final Duration timeBudget;

    HttpIconFetcher(IconsProperties icons) {
        timeBudget = icons.timeout().multipliedBy(TIME_BUDGET_TIMEOUTS);
        dashboardIconsBaseUrl = icons.dashboardIconsBaseUrl();
        maxBytes = Math.toIntExact(icons.maxBytes().toBytes());
        httpClient = HttpClient.newBuilder()
                .connectTimeout(icons.timeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        // Applies to the whole exchange, body included: a server that trickles bytes cannot hold a download forever.
        requestFactory.setReadTimeout(icons.timeout());
        restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.USER_AGENT, userAgent())
                .build();
    }

    @Override
    public Optional<Image> fromAppPage(AppUrl appUrl) {
        var pageUri = URI.create(appUrl.value());
        // Page redirects never leave its host, so this is also the host of the final page.
        var scope = FetchScope.forAppPage(pageUri.getHost(), timeBudget);
        List<URI> candidates;
        try {
            var page = download(pageUri, PAGE_ACCEPT, Redirects.SAME_HOST, Oversize.TRUNCATE, scope);
            candidates = extractor.candidates(page.text(), page.uri(), manifestUri -> manifest(manifestUri, scope));
        } catch (DownloadFailedException failure) {
            if (failure.reason() != Reason.HTTP_ERROR) {
                // Unreachable, or behind forward-auth (redirected to the login portal of another host): no icon here.
                log.debug("Icon discovery skipped for {}: {}", describe(pageUri), failure.getMessage());
                return Optional.empty();
            }
            candidates = List.of(pageUri.resolve("/favicon.ico"));
        }
        return candidates.stream()
                .map(candidate -> image(candidate, Redirects.SAME_HOST, scope))
                .flatMap(Optional::stream)
                .findFirst();
    }

    @Override
    public Optional<Image> dashboardIcon(String name) {
        return image(
                URI.create(dashboardIconsBaseUrl + "/png/" + name + ".png"),
                Redirects.ANY_HOST,
                FetchScope.anyHost(timeBudget));
    }

    @Override
    public Optional<Image> fromUrl(String imageUrl) {
        try {
            return image(URI.create(imageUrl), Redirects.ANY_HOST, FetchScope.anyHost(timeBudget));
        } catch (IllegalArgumentException invalidUrl) {
            log.debug("Invalid icon URL");
            return Optional.empty();
        }
    }

    @Override
    public void close() {
        httpClient.close();
    }

    private Optional<String> manifest(URI manifestUri, FetchScope scope) {
        try {
            return Optional.of(download(manifestUri, MANIFEST_ACCEPT, Redirects.SAME_HOST, Oversize.TRUNCATE, scope)
                    .text());
        } catch (DownloadFailedException failure) {
            log.debug("Web app manifest {} ignored: {}", describe(manifestUri), failure.getMessage());
            return Optional.empty();
        }
    }

    private Optional<Image> image(URI uri, Redirects redirects, FetchScope scope) {
        try {
            var downloaded = download(uri, IMAGE_ACCEPT, redirects, Oversize.REJECT, scope);
            return Optional.of(Image.create(downloaded.content(), maxBytes));
        } catch (DownloadFailedException | InvalidImageException | ImageTooLargeException rejected) {
            log.debug("Icon candidate {} rejected: {}", describe(uri), rejected.getMessage());
            return Optional.empty();
        }
    }

    private Downloaded download(URI uri, String accept, Redirects redirects, Oversize oversize, FetchScope scope)
            throws DownloadFailedException {
        var current = uri;
        for (var redirectCount = 0; ; redirectCount++) {
            if (!isHttp(current)) {
                throw new DownloadFailedException(Reason.UNSUPPORTED_URL, "only http(s) URLs are fetched");
            }
            scope.checkAllowed(current);
            switch (exchange(current, accept, oversize)) {
                case Response.Body body -> {
                    return new Downloaded(current, body.content(), body.charset());
                }
                case Response.Failure failure -> throw new DownloadFailedException(failure.reason(), failure.detail());
                case Response.Redirect(var location) -> {
                    if (redirectCount == MAX_REDIRECTS) {
                        throw new DownloadFailedException(
                                Reason.TOO_MANY_REDIRECTS, "more than " + MAX_REDIRECTS + " redirects");
                    }
                    var next = resolve(current, location);
                    if (redirects == Redirects.SAME_HOST && !sameHost(current, next)) {
                        throw new DownloadFailedException(
                                Reason.REDIRECTED_TO_OTHER_HOST, "redirected to another host");
                    }
                    current = next;
                }
            }
        }
    }

    private Response exchange(URI uri, String accept, Oversize oversize) throws DownloadFailedException {
        try {
            return Objects.requireNonNull(restClient
                    .get()
                    .uri(uri)
                    .header(HttpHeaders.ACCEPT, accept)
                    .exchange((request, response) -> {
                        var status = response.getStatusCode();
                        var headers = response.getHeaders();
                        if (status.is3xxRedirection() && headers.getLocation() != null) {
                            return new Response.Redirect(headers.getLocation());
                        }
                        if (!status.is2xxSuccessful()) {
                            return new Response.Failure(Reason.HTTP_ERROR, "HTTP status " + status.value());
                        }
                        if (oversize == Oversize.REJECT && headers.getContentLength() > maxBytes) {
                            return new Response.Failure(Reason.TOO_LARGE, "larger than " + maxBytes + " bytes");
                        }
                        var content = readAtMost(response.getBody(), maxBytes + 1);
                        if (content.length > maxBytes) {
                            if (oversize == Oversize.REJECT) {
                                return new Response.Failure(Reason.TOO_LARGE, "larger than " + maxBytes + " bytes");
                            }
                            content = Arrays.copyOf(content, maxBytes);
                        }
                        return new Response.Body(content, charsetOf(headers.getContentType()));
                    }));
        } catch (RestClientException failure) {
            // The message of the wrapping exception contains the full URL; its cause tells what went wrong.
            var cause = failure.getMostSpecificCause();
            throw new DownloadFailedException(
                    Reason.UNREACHABLE, cause.getClass().getSimpleName() + " " + cause.getMessage());
        } catch (IllegalArgumentException invalidUrl) {
            throw new DownloadFailedException(Reason.UNSUPPORTED_URL, "invalid URL");
        }
    }

    private static byte[] readAtMost(InputStream body, int limit) throws IOException {
        try (body) {
            return body.readNBytes(limit);
        }
    }

    private static Charset charsetOf(@Nullable MediaType contentType) {
        return contentType != null && contentType.getCharset() != null
                ? contentType.getCharset()
                : StandardCharsets.UTF_8;
    }

    private static URI resolve(URI current, URI location) throws DownloadFailedException {
        try {
            return current.resolve(location);
        } catch (IllegalArgumentException invalidLocation) {
            throw new DownloadFailedException(Reason.UNSUPPORTED_URL, "invalid redirect location");
        }
    }

    private static boolean isHttp(URI uri) {
        return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                && uri.getHost() != null;
    }

    private static boolean sameHost(URI current, URI next) {
        return current.getHost().equalsIgnoreCase(next.getHost());
    }

    /** Scheme, host and path only: query strings and user info may carry credentials and are never logged. */
    private static String describe(URI uri) {
        var port = uri.getPort() < 0 ? "" : ":" + uri.getPort();
        return uri.getScheme() + "://" + uri.getHost() + port + Objects.requireNonNullElse(uri.getRawPath(), "");
    }

    private static String userAgent() {
        var version = RemHomeApplication.class.getPackage().getImplementationVersion();
        return "rem-home/" + Objects.requireNonNullElse(version, "dev");
    }

    /** Whether redirects may leave the host of the requested URL. */
    private enum Redirects {
        /** For app pages: a redirect to another host is the login portal of a forward-auth proxy, not an icon. */
        SAME_HOST,
        ANY_HOST
    }

    private enum Oversize {
        /** HTML and manifests: the icon links are at the beginning, the rest is not needed. */
        TRUNCATE,
        REJECT
    }

    private enum Reason {
        UNSUPPORTED_URL,
        TIME_BUDGET_EXHAUSTED,
        NON_PUBLIC_ADDRESS,
        UNREACHABLE,
        HTTP_ERROR,
        TOO_LARGE,
        TOO_MANY_REDIRECTS,
        REDIRECTED_TO_OTHER_HOST
    }

    private sealed interface Response {

        record Body(byte[] content, Charset charset) implements Response {}

        record Redirect(URI location) implements Response {}

        record Failure(Reason reason, String detail) implements Response {}
    }

    /**
     * Bounds shared by every request of one fetch.
     *
     * @param deadlineNanos {@link System#nanoTime()} after which no further request is started (one already started
     *     still ends within its own timeout)
     * @param appHost host of the app page whose content chose the URLs; {@code null} when an administrator chose them
     */
    private record FetchScope(long deadlineNanos, @Nullable String appHost) {

        static FetchScope forAppPage(String appHost, Duration timeBudget) {
            return new FetchScope(System.nanoTime() + timeBudget.toNanos(), appHost);
        }

        static FetchScope anyHost(Duration timeBudget) {
            return new FetchScope(System.nanoTime() + timeBudget.toNanos(), null);
        }

        void checkAllowed(URI uri) throws DownloadFailedException {
            if (System.nanoTime() - deadlineNanos > 0) {
                throw new DownloadFailedException(Reason.TIME_BUDGET_EXHAUSTED, "time budget exhausted");
            }
            if (appHost != null && !appHost.equalsIgnoreCase(uri.getHost())) {
                requirePublicAddresses(uri.getHost());
            }
        }

        /**
         * The JDK client resolves the host again when it connects. The JVM caches successful lookups (30 s by default,
         * {@code networkaddress.cache.ttl}) whatever the DNS TTL, so the connection normally uses the addresses checked
         * here; only a cache expiry between this check and the connection would let a rebinding DNS server answer
         * differently. Pinning the address is not possible without breaking TLS host name verification.
         */
        private static void requirePublicAddresses(String host) throws DownloadFailedException {
            InetAddress[] addresses;
            try {
                addresses = InetAddress.getAllByName(host);
            } catch (UnknownHostException unknownHost) {
                throw new DownloadFailedException(Reason.UNREACHABLE, "unknown host");
            }
            if (!Arrays.stream(addresses).allMatch(PublicAddresses::isPublic)) {
                throw new DownloadFailedException(
                        Reason.NON_PUBLIC_ADDRESS, "another host than the app page with a non-public address");
            }
        }
    }

    private record Downloaded(URI uri, byte[] content, Charset charset) {

        String text() {
            return new String(content, charset);
        }
    }

    private static final class DownloadFailedException extends Exception {

        private final Reason reason;

        DownloadFailedException(Reason reason, @Nullable String detail) {
            super(reason + (detail == null ? "" : ": " + detail), null, false, false);
            this.reason = reason;
        }

        Reason reason() {
            return reason;
        }
    }
}
