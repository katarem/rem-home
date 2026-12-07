package io.github.katarem.remhome.shared.infrastructure.http;

import io.github.katarem.remhome.RemHomeApplication;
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
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Downloads one resource with the JDK HTTP client within fixed bounds: http(s) only, a timeout for each exchange (body
 * included), at most {@code maxBytes} read, and at most {@value #MAX_REDIRECTS} redirects followed by hand, each hop
 * checked by the caller's {@link DownloadScope} before it is requested. Failures are reported as
 * {@link DownloadFailedException}s whose messages never contain the URL.
 *
 * <p>Host checks based on DNS ({@link #requirePublicAddresses}) share one caveat: the JDK client resolves the host again
 * when it connects. The JVM caches successful lookups (30 s by default, {@code networkaddress.cache.ttl}) whatever the
 * DNS TTL, so the connection normally uses the addresses checked; only a cache expiry between the check and the
 * connection would let a rebinding DNS server answer differently. Pinning the address is not possible without breaking
 * TLS host name verification.
 */
public final class BoundedHttpDownloader implements AutoCloseable {

    public static final int MAX_REDIRECTS = 5;

    private final HttpClient httpClient;
    private final RestClient restClient;
    private final int maxBytes;

    /**
     * @param timeout connect timeout, and limit of each whole exchange (body included)
     * @param maxBytes largest body read
     */
    public BoundedHttpDownloader(Duration timeout, int maxBytes) {
        this.maxBytes = maxBytes;
        httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        // Applies to the whole exchange, body included: a server that trickles bytes cannot hold a download forever.
        requestFactory.setReadTimeout(timeout);
        restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.USER_AGENT, userAgent())
                .build();
    }

    /**
     * Downloads {@code uri}, following redirects by hand.
     *
     * @param accept value of the {@code Accept} header
     * @param scope checked before every request, the first one and each redirect
     * @throws DownloadFailedException when the resource cannot be obtained within the bounds
     */
    public Downloaded download(URI uri, String accept, Redirects redirects, Oversize oversize, DownloadScope scope)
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

    @Override
    public void close() {
        httpClient.close();
    }

    /**
     * Fails unless every address of {@code host} is public (see {@link PublicAddresses}). Mind the DNS rebinding caveat
     * in the class documentation.
     *
     * @throws DownloadFailedException {@link Reason#NON_PUBLIC_ADDRESS} or, when the host is unknown,
     *     {@link Reason#UNREACHABLE}
     */
    public static void requirePublicAddresses(String host, HostResolver resolver) throws DownloadFailedException {
        InetAddress[] addresses;
        try {
            addresses = resolver.resolve(host);
        } catch (UnknownHostException unknownHost) {
            throw new DownloadFailedException(Reason.UNREACHABLE, "unknown host");
        }
        if (!Arrays.stream(addresses).allMatch(PublicAddresses::isPublic)) {
            throw new DownloadFailedException(Reason.NON_PUBLIC_ADDRESS, "host with a non-public address");
        }
    }

    /** Scheme, host and path only: query strings and user info may carry credentials and are never logged. */
    public static String describe(URI uri) {
        var port = uri.getPort() < 0 ? "" : ":" + uri.getPort();
        return uri.getScheme() + "://" + uri.getHost() + port + Objects.requireNonNullElse(uri.getRawPath(), "");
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

    private static String userAgent() {
        var version = RemHomeApplication.class.getPackage().getImplementationVersion();
        return "rem-home/" + Objects.requireNonNullElse(version, "dev");
    }

    /** Whether redirects may leave the host of the requested URL. */
    public enum Redirects {
        /** For app pages: a redirect to another host is the login portal of a forward-auth proxy, not an icon. */
        SAME_HOST,
        ANY_HOST
    }

    /** What to do with a body larger than the limit. */
    public enum Oversize {
        /** HTML and manifests: the icon links are at the beginning, the rest is not needed. */
        TRUNCATE,
        REJECT
    }

    public enum Reason {
        UNSUPPORTED_URL,
        TIME_BUDGET_EXHAUSTED,
        NON_PUBLIC_ADDRESS,
        UNREACHABLE,
        HTTP_ERROR,
        TOO_LARGE,
        TOO_MANY_REDIRECTS,
        REDIRECTED_TO_OTHER_HOST
    }

    /** Decides, before each request of a download (redirects included), whether that URL may be requested. */
    @FunctionalInterface
    public interface DownloadScope {

        /**
         * @throws DownloadFailedException when the URL must not be requested
         */
        void checkAllowed(URI uri) throws DownloadFailedException;
    }

    /** Resolves a host name to its addresses; {@link #SYSTEM} outside tests. */
    @FunctionalInterface
    public interface HostResolver {

        HostResolver SYSTEM = InetAddress::getAllByName;

        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    private sealed interface Response {

        record Body(byte[] content, Charset charset) implements Response {}

        record Redirect(URI location) implements Response {}

        record Failure(Reason reason, String detail) implements Response {}
    }

    /**
     * @param uri the URL that answered with the content, after redirects
     */
    public record Downloaded(URI uri, byte[] content, Charset charset) {

        public String text() {
            return new String(content, charset);
        }
    }

    /** The resource could not be obtained; the message tells why, without the URL. */
    public static final class DownloadFailedException extends Exception {

        private final Reason reason;

        public DownloadFailedException(Reason reason, @Nullable String detail) {
            super(reason + (detail == null ? "" : ": " + detail), null, false, false);
            this.reason = reason;
        }

        public Reason reason() {
            return reason;
        }
    }
}
