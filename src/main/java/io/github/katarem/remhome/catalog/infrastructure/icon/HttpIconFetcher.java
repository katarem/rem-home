package io.github.katarem.remhome.catalog.infrastructure.icon;

import static io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.describe;

import io.github.katarem.remhome.catalog.application.IconFetcher;
import io.github.katarem.remhome.catalog.domain.AppUrl;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageTooLargeException;
import io.github.katarem.remhome.media.domain.InvalidImageException;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.DownloadFailedException;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.DownloadScope;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.HostResolver;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.Oversize;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.Reason;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.Redirects;
import io.github.katarem.remhome.shared.infrastructure.http.PublicAddresses;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Downloads icons with a {@link BoundedHttpDownloader}. Administrators define the app and image URLs, and reaching
 * internal services is the point of a homelab launcher, so those are not restricted by address. Every download is
 * bounded instead: http(s) only, a timeout for each exchange, a time budget of {@value #TIME_BUDGET_TIMEOUTS} timeouts
 * for the whole fetch, at most {@code rem-home.icons.max-bytes} read, at most
 * {@value BoundedHttpDownloader#MAX_REDIRECTS} redirects followed by hand, and images accepted by their content (magic
 * bytes), never by their headers.
 *
 * <p>The icon and manifest URLs found on an app page are not chosen by an administrator: the page may be an external
 * site or a compromised app. They are limited to {@value IconCandidateExtractor#MAX_REQUESTS} requests, and those on
 * another host than the page are only fetched when the host resolves to public addresses only (see
 * {@link PublicAddresses}), so a page cannot make rem-home send requests into the homelab network.
 */
@Component
class HttpIconFetcher implements IconFetcher, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(HttpIconFetcher.class);

    /** Time allowed for one fetch (a whole icon discovery, or one image), in multiples of the request timeout. */
    static final int TIME_BUDGET_TIMEOUTS = 3;

    private static final String PAGE_ACCEPT = "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8";
    private static final String MANIFEST_ACCEPT = "application/manifest+json,application/json;q=0.9,*/*;q=0.8";
    private static final String IMAGE_ACCEPT = "image/svg+xml,image/png,image/*;q=0.9,*/*;q=0.5";

    private final BoundedHttpDownloader downloader;
    private final IconCandidateExtractor extractor = new IconCandidateExtractor();
    private final String dashboardIconsBaseUrl;
    private final int maxBytes;
    private final Duration timeBudget;

    HttpIconFetcher(IconsProperties icons) {
        timeBudget = icons.timeout().multipliedBy(TIME_BUDGET_TIMEOUTS);
        dashboardIconsBaseUrl = icons.dashboardIconsBaseUrl();
        maxBytes = Math.toIntExact(icons.maxBytes().toBytes());
        downloader = new BoundedHttpDownloader(icons.timeout(), maxBytes);
    }

    @Override
    public Optional<Image> fromAppPage(AppUrl appUrl) {
        var pageUri = URI.create(appUrl.value());
        // Page redirects never leave its host, so this is also the host of the final page.
        var scope = FetchScope.forAppPage(pageUri.getHost(), timeBudget);
        List<URI> candidates;
        try {
            var page = downloader.download(pageUri, PAGE_ACCEPT, Redirects.SAME_HOST, Oversize.TRUNCATE, scope);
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
        downloader.close();
    }

    private Optional<String> manifest(URI manifestUri, FetchScope scope) {
        try {
            return Optional.of(downloader
                    .download(manifestUri, MANIFEST_ACCEPT, Redirects.SAME_HOST, Oversize.TRUNCATE, scope)
                    .text());
        } catch (DownloadFailedException failure) {
            log.debug("Web app manifest {} ignored: {}", describe(manifestUri), failure.getMessage());
            return Optional.empty();
        }
    }

    private Optional<Image> image(URI uri, Redirects redirects, FetchScope scope) {
        try {
            var downloaded = downloader.download(uri, IMAGE_ACCEPT, redirects, Oversize.REJECT, scope);
            return Optional.of(Image.create(downloaded.content(), maxBytes));
        } catch (DownloadFailedException | InvalidImageException | ImageTooLargeException rejected) {
            log.debug("Icon candidate {} rejected: {}", describe(uri), rejected.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Bounds shared by every request of one fetch.
     *
     * @param deadlineNanos {@link System#nanoTime()} after which no further request is started (one already started
     *     still ends within its own timeout)
     * @param appHost host of the app page whose content chose the URLs; {@code null} when an administrator chose them
     */
    private record FetchScope(long deadlineNanos, @Nullable String appHost) implements DownloadScope {

        static FetchScope forAppPage(String appHost, Duration timeBudget) {
            return new FetchScope(System.nanoTime() + timeBudget.toNanos(), appHost);
        }

        static FetchScope anyHost(Duration timeBudget) {
            return new FetchScope(System.nanoTime() + timeBudget.toNanos(), null);
        }

        @Override
        public void checkAllowed(URI uri) throws DownloadFailedException {
            if (System.nanoTime() - deadlineNanos > 0) {
                throw new DownloadFailedException(Reason.TIME_BUDGET_EXHAUSTED, "time budget exhausted");
            }
            if (appHost != null && !appHost.equalsIgnoreCase(uri.getHost())) {
                // Another host than the app page: only public addresses (see the DNS caveat of the downloader).
                BoundedHttpDownloader.requirePublicAddresses(uri.getHost(), HostResolver.SYSTEM);
            }
        }
    }
}
