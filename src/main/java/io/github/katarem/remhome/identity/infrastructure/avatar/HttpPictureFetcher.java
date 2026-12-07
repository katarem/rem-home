package io.github.katarem.remhome.identity.infrastructure.avatar;

import static io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.describe;

import io.github.katarem.remhome.identity.application.PictureFetcher;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageTooLargeException;
import io.github.katarem.remhome.media.domain.InvalidImageException;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.DownloadFailedException;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.DownloadScope;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.Oversize;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.Reason;
import io.github.katarem.remhome.shared.infrastructure.http.BoundedHttpDownloader.Redirects;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Downloads user pictures with a {@link BoundedHttpDownloader}: every hop (first request and redirects) must be allowed
 * by the {@link AvatarHostPolicy}, the whole download has a time budget of {@value #TIME_BUDGET_TIMEOUTS} timeouts, and
 * the content must be a supported image (detected from its bytes) of at most {@link Image#MAX_AVATAR_BYTES}.
 */
class HttpPictureFetcher implements PictureFetcher, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(HttpPictureFetcher.class);

    /** Time allowed for one picture, redirects included, in multiples of the request timeout. */
    static final int TIME_BUDGET_TIMEOUTS = 3;

    private static final String IMAGE_ACCEPT =
            "image/webp,image/png,image/jpeg,image/gif,image/svg+xml;q=0.9,*/*;q=0.5";

    private final AvatarHostPolicy hostPolicy;
    private final BoundedHttpDownloader downloader;
    private final Duration timeBudget;

    HttpPictureFetcher(AvatarHostPolicy hostPolicy, Duration timeout) {
        this.hostPolicy = hostPolicy;
        this.timeBudget = timeout.multipliedBy(TIME_BUDGET_TIMEOUTS);
        this.downloader = new BoundedHttpDownloader(timeout, Math.toIntExact(Image.MAX_AVATAR_BYTES));
    }

    @Override
    public Optional<Image> fetch(String pictureUrl) {
        URI uri;
        try {
            uri = URI.create(pictureUrl);
        } catch (IllegalArgumentException invalidUrl) {
            log.debug("Invalid picture URL");
            return Optional.empty();
        }
        try {
            var downloaded =
                    downloader.download(uri, IMAGE_ACCEPT, Redirects.ANY_HOST, Oversize.REJECT, scopeWithinBudget());
            return Optional.of(Image.create(downloaded.content(), Image.MAX_AVATAR_BYTES));
        } catch (DownloadFailedException | InvalidImageException | ImageTooLargeException rejected) {
            log.debug("Picture {} rejected: {}", describe(uri), rejected.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void close() {
        downloader.close();
    }

    private DownloadScope scopeWithinBudget() {
        var deadlineNanos = System.nanoTime() + timeBudget.toNanos();
        return hop -> {
            if (System.nanoTime() - deadlineNanos > 0) {
                throw new DownloadFailedException(Reason.TIME_BUDGET_EXHAUSTED, "time budget exhausted");
            }
            hostPolicy.check(hop);
        };
    }
}
