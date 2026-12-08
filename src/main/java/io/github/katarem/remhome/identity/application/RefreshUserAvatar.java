package io.github.katarem.remhome.identity.application;

import io.github.katarem.remhome.identity.domain.UserAvatar;
import io.github.katarem.remhome.identity.domain.UserAvatar.Source;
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
 * Brings the avatar of a user in line with the directory and the identity provider at sign-in. The photo of the user
 * in the LDAP directory, read at every sign-in, wins: it is stored (or kept when its content did not change) and the
 * picture URL is not used. Without a directory photo, the avatar follows the picture URL the identity provider sent
 * (see {@link UserAvatar#refreshFor}): a new or stale picture is downloaded and stored, replacing (and deleting) the
 * previous image, and the avatar is removed when the provider no longer sends a picture.
 *
 * <p>A photo removed from the directory (or a user no longer found there) removes the directory avatar before the
 * picture URL is considered. When the directory cannot be read, a directory avatar is kept untouched, so a directory
 * restart never removes a working avatar; a user without one goes through the picture URL.
 *
 * <p>Not transactional as a whole, like the refresh of app icons: the directory lookup and the download can take
 * seconds and must not hold a database connection or lock. Results are stored under a lock of the current avatar; a
 * downloaded picture is discarded when a concurrent refresh already stored the same URL, or a directory photo, after
 * this one started. When the picture cannot be obtained the current avatar is kept (and retried at the next sign-in),
 * so a temporarily unreachable host never removes a working avatar.
 */
public class RefreshUserAvatar {

    private static final Logger log = LoggerFactory.getLogger(RefreshUserAvatar.class);

    private final UserAvatarRepository avatars;
    private final ImageRepository images;
    private final PictureFetcher pictureFetcher;
    private final DirectoryPhotoReader directoryPhotoReader;
    private final TransactionOperations transactions;
    private final Clock clock;
    private final Duration maxAge;

    /**
     * @param directoryPhotoReader {@link DirectoryPhotoReader#DISABLED} when no directory is configured
     * @param maxAge age after which a picture is downloaded again even if its URL did not change
     */
    public RefreshUserAvatar(
            UserAvatarRepository avatars,
            ImageRepository images,
            PictureFetcher pictureFetcher,
            DirectoryPhotoReader directoryPhotoReader,
            TransactionOperations transactions,
            Clock clock,
            Duration maxAge) {
        this.avatars = avatars;
        this.images = images;
        this.pictureFetcher = pictureFetcher;
        this.directoryPhotoReader = directoryPhotoReader;
        this.transactions = transactions;
        this.clock = clock;
        this.maxAge = maxAge;
    }

    /**
     * @param pictureUrl the picture URL sent by the identity provider, or {@code null} when it sent none
     */
    public void refresh(String username, @Nullable String pictureUrl) {
        var startedAt = clock.instant();
        switch (directoryPhotoReader.read(username)) {
            case DirectoryPhoto.Found found ->
                transactions.executeWithoutResult(status -> storeDirectoryPhoto(username, found.image()));
            case DirectoryPhoto.NoPhoto.UNAVAILABLE -> {
                var current = currentAvatarOf(username);
                if (current != null && current.isFromDirectory()) {
                    log.debug("Directory unavailable; keeping the directory avatar");
                    return;
                }
                refreshFromPicture(username, pictureUrl, current, startedAt);
            }
            case DirectoryPhoto.NoPhoto.MISSING -> {
                var current = currentAvatarOf(username);
                if (current != null && current.isFromDirectory()) {
                    transactions.executeWithoutResult(status -> remove(username, Source.DIRECTORY));
                    current = null;
                }
                refreshFromPicture(username, pictureUrl, current, startedAt);
            }
        }
    }

    private @Nullable UserAvatar currentAvatarOf(String username) {
        var current = transactions.execute(status -> avatars.findByUsername(username));
        return current == null ? null : current.orElse(null);
    }

    private void storeDirectoryPhoto(String username, Image photo) {
        var current = avatars.findByUsernameForUpdate(username);
        var obtainedAt = clock.instant();
        if (current.isPresent() && current.get().isFromDirectory() && hasContentOf(current.get(), photo)) {
            avatars.save(current.get().fetchedAgainAt(obtainedAt));
            return;
        }
        images.save(photo);
        avatars.save(UserAvatar.fromDirectory(username, photo.id(), obtainedAt));
        current.map(UserAvatar::imageId).ifPresent(images::delete);
    }

    private void refreshFromPicture(
            String username, @Nullable String pictureUrl, @Nullable UserAvatar current, Instant startedAt) {
        switch (UserAvatar.refreshFor(current, pictureUrl, startedAt, maxAge)) {
            case KEEP -> log.debug("Avatar is up to date");
            case REMOVE -> transactions.executeWithoutResult(status -> remove(username, Source.PICTURE_URL));
            case FETCH -> fetchAndStore(username, pictureUrl, startedAt);
        }
    }

    private void fetchAndStore(String username, String pictureUrl, Instant startedAt) {
        var image = pictureFetcher.fetch(pictureUrl);
        if (image.isEmpty()) {
            log.debug("No picture could be obtained; keeping the current avatar");
            return;
        }
        transactions.executeWithoutResult(status -> storePicture(username, pictureUrl, image.get(), startedAt));
    }

    private void storePicture(String username, String pictureUrl, Image image, Instant startedAt) {
        var current = avatars.findByUsernameForUpdate(username);
        if (current.isPresent()
                && (current.get().isFrom(pictureUrl) || current.get().isFromDirectory())
                && current.get().wasFetchedAfter(startedAt)) {
            log.debug("Fetched picture discarded: a concurrent refresh already stored an avatar");
            return;
        }
        var fetchedAt = clock.instant();
        if (current.isPresent() && current.get().isFrom(pictureUrl) && hasContentOf(current.get(), image)) {
            avatars.save(current.get().fetchedAgainAt(fetchedAt));
            return;
        }
        images.save(image);
        avatars.save(UserAvatar.fromPicture(username, image.id(), pictureUrl, fetchedAt));
        current.map(UserAvatar::imageId).ifPresent(images::delete);
    }

    /** Removes the avatar of {@code username} if, under the lock, it still comes from {@code source}. */
    private void remove(String username, Source source) {
        var current = avatars.findByUsernameForUpdate(username);
        if (current.isEmpty() || current.get().source() != source) {
            return;
        }
        // The avatar references its image: delete the avatar first.
        avatars.delete(username);
        images.delete(current.get().imageId());
        log.debug(
                source == Source.DIRECTORY
                        ? "Avatar removed: the directory no longer has a photo of the user"
                        : "Avatar removed: the identity provider no longer sends a picture");
    }

    private boolean hasContentOf(UserAvatar avatar, Image image) {
        return images.findById(avatar.imageId())
                .map(stored -> stored.sha256().equals(image.sha256()))
                .orElse(false);
    }
}
