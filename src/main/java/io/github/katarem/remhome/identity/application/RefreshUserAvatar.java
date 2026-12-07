package io.github.katarem.remhome.identity.application;

import io.github.katarem.remhome.identity.domain.UserAvatar;
import io.github.katarem.remhome.identity.domain.UserAvatarRepository;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Brings the avatar of a user in line with the picture URL the identity provider sent at sign-in (see
 * {@link UserAvatar#refreshFor}): downloads and stores a new or stale picture, replacing (and deleting) the previous
 * image, or removes the avatar when the provider no longer sends a picture.
 *
 * <p>Not transactional as a whole, like the refresh of app icons: the download can take seconds and must not hold a
 * database connection or lock. The result is stored under a lock of the current avatar and discarded when a concurrent
 * refresh already stored the same URL after this one started. When the picture cannot be obtained the current avatar
 * is kept (and retried at the next sign-in), so a temporarily unreachable host never removes a working avatar.
 */
public class RefreshUserAvatar {

    private static final Logger log = LoggerFactory.getLogger(RefreshUserAvatar.class);

    private final UserAvatarRepository avatars;
    private final ImageRepository images;
    private final PictureFetcher pictureFetcher;
    private final TransactionOperations transactions;
    private final Clock clock;
    private final Duration maxAge;

    /**
     * @param maxAge age after which a picture is downloaded again even if its URL did not change
     */
    public RefreshUserAvatar(
            UserAvatarRepository avatars,
            ImageRepository images,
            PictureFetcher pictureFetcher,
            TransactionOperations transactions,
            Clock clock,
            Duration maxAge) {
        this.avatars = avatars;
        this.images = images;
        this.pictureFetcher = pictureFetcher;
        this.transactions = transactions;
        this.clock = clock;
        this.maxAge = maxAge;
    }

    /**
     * @param pictureUrl the picture URL sent by the identity provider, or {@code null} when it sent none
     */
    public void refresh(String username, @Nullable String pictureUrl) {
        var startedAt = clock.instant();
        var current = transactions.execute(status -> avatars.findByUsername(username));
        var currentAvatar = current == null ? null : current.orElse(null);
        switch (UserAvatar.refreshFor(currentAvatar, pictureUrl, startedAt, maxAge)) {
            case KEEP -> log.debug("Avatar of user {} is up to date", username);
            case REMOVE -> transactions.executeWithoutResult(status -> remove(username));
            case FETCH -> fetchAndStore(username, pictureUrl, startedAt);
        }
    }

    private void fetchAndStore(String username, String pictureUrl, Instant startedAt) {
        var image = pictureFetcher.fetch(pictureUrl);
        if (image.isEmpty()) {
            log.debug("No picture could be obtained for user {}; keeping the current avatar", username);
            return;
        }
        transactions.executeWithoutResult(status -> store(username, pictureUrl, image.get(), startedAt));
    }

    private void store(String username, String pictureUrl, Image image, Instant startedAt) {
        var current = avatars.findByUsernameForUpdate(username);
        if (current.isPresent()
                && current.get().isFrom(pictureUrl)
                && current.get().wasFetchedAfter(startedAt)) {
            log.debug("Fetched picture of user {} discarded: a concurrent refresh already stored it", username);
            return;
        }
        var fetchedAt = clock.instant();
        if (current.isPresent() && current.get().isFrom(pictureUrl) && hasContentOf(current.get(), image)) {
            avatars.save(current.get().fetchedAgainAt(fetchedAt));
            return;
        }
        images.save(image);
        avatars.save(new UserAvatar(username, image.id(), pictureUrl, fetchedAt));
        current.map(UserAvatar::imageId).ifPresent(images::delete);
    }

    private void remove(String username) {
        var current = avatars.findByUsernameForUpdate(username);
        if (current.isEmpty()) {
            return;
        }
        // The avatar references its image: delete the avatar first.
        avatars.delete(username);
        images.delete(current.get().imageId());
        log.debug("Avatar of user {} removed: the identity provider no longer sends a picture", username);
    }

    private boolean hasContentOf(UserAvatar avatar, Image image) {
        return images.findById(avatar.imageId())
                .map(stored -> stored.sha256().equals(image.sha256()))
                .orElse(false);
    }
}
