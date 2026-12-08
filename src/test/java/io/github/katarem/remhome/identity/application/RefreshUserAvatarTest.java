package io.github.katarem.remhome.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.identity.domain.UserAvatar;
import io.github.katarem.remhome.identity.domain.UserAvatarRepository;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

class RefreshUserAvatarTest {

    private static final byte[] PNG = Base64.getDecoder()
            .decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");
    private static final byte[] GIF =
            Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7");
    /** The JPEG signature followed by a few bytes: enough for format detection. */
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};

    private static final String PICTURE_URL = "https://auth.example.com/avatars/alice.png";
    private static final String OTHER_PICTURE_URL = "https://auth.example.com/avatars/alice-2.png";
    private static final Duration MAX_AGE = Duration.ofHours(24);
    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

    private final List<String> operations = new ArrayList<>();
    private final InMemoryAvatars avatars = new InMemoryAvatars(operations);
    private final InMemoryImages images = new InMemoryImages(operations);
    private final StubPictureFetcher fetcher = new StubPictureFetcher();
    private final StubDirectoryPhotoReader directory = new StubDirectoryPhotoReader();
    private final MutableClock clock = new MutableClock(NOW);
    private final RefreshUserAvatar refreshUserAvatar = new RefreshUserAvatar(
            avatars, images, fetcher, directory, TransactionOperations.withoutTransaction(), clock, MAX_AGE);

    private static Image image(byte[] content) {
        return Image.create(content, Image.MAX_AVATAR_BYTES);
    }

    private UserAvatar existingAvatar(String sourceUrl, byte[] content, Instant fetchedAt) {
        var image = images.save(image(content));
        var avatar = avatars.save(UserAvatar.fromPicture("alice", image.id(), sourceUrl, fetchedAt));
        operations.clear();
        return avatar;
    }

    private UserAvatar existingDirectoryAvatar(byte[] content, Instant fetchedAt) {
        var image = images.save(image(content));
        var avatar = avatars.save(UserAvatar.fromDirectory("alice", image.id(), fetchedAt));
        operations.clear();
        return avatar;
    }

    @Test
    void should_store_picture_when_user_has_no_avatar() {
        // given
        var picture = image(PNG);
        fetcher.result = Optional.of(picture);

        // when
        refreshUserAvatar.refresh("alice", PICTURE_URL);

        // then
        assertThat(avatars.findByUsername("alice"))
                .contains(UserAvatar.fromPicture("alice", picture.id(), PICTURE_URL, NOW));
        assertThat(images.stored.keySet()).containsExactly(picture.id());
        assertThat(fetcher.requests).containsExactly(PICTURE_URL);
    }

    @Test
    void should_replace_avatar_and_delete_previous_image_when_picture_url_changes() {
        // given
        var previous = existingAvatar(PICTURE_URL, PNG, NOW.minusSeconds(60));
        var picture = image(GIF);
        fetcher.result = Optional.of(picture);

        // when
        refreshUserAvatar.refresh("alice", OTHER_PICTURE_URL);

        // then
        assertThat(avatars.findByUsername("alice"))
                .contains(UserAvatar.fromPicture("alice", picture.id(), OTHER_PICTURE_URL, NOW));
        assertThat(images.stored.keySet()).containsExactly(picture.id());
        assertThat(operations)
                .containsExactly(
                        "save image " + picture.id(), "save avatar alice", "delete image " + previous.imageId());
    }

    @Test
    void should_keep_image_and_update_fetch_time_when_stale_picture_has_same_content() {
        // given
        var current = existingAvatar(PICTURE_URL, PNG, NOW.minus(MAX_AGE));
        fetcher.result = Optional.of(image(PNG));

        // when
        refreshUserAvatar.refresh("alice", PICTURE_URL);

        // then
        assertThat(avatars.findByUsername("alice")).contains(current.fetchedAgainAt(NOW));
        assertThat(images.stored.keySet()).containsExactly(current.imageId());
        assertThat(fetcher.requests).containsExactly(PICTURE_URL);
    }

    @Test
    void should_replace_image_when_stale_picture_content_changed() {
        // given
        var current = existingAvatar(PICTURE_URL, PNG, NOW.minus(MAX_AGE));
        var picture = image(GIF);
        fetcher.result = Optional.of(picture);

        // when
        refreshUserAvatar.refresh("alice", PICTURE_URL);

        // then
        assertThat(avatars.findByUsername("alice"))
                .contains(UserAvatar.fromPicture("alice", picture.id(), PICTURE_URL, NOW));
        assertThat(images.stored).doesNotContainKey(current.imageId()).containsKey(picture.id());
    }

    @Test
    void should_not_fetch_when_picture_url_is_unchanged_and_fresh() {
        // given
        var current = existingAvatar(PICTURE_URL, PNG, NOW.minus(MAX_AGE).plusSeconds(1));

        // when
        refreshUserAvatar.refresh("alice", PICTURE_URL);

        // then
        assertThat(fetcher.requests).isEmpty();
        assertThat(avatars.findByUsername("alice")).contains(current);
        assertThat(operations).isEmpty();
    }

    @Test
    void should_keep_current_avatar_when_picture_cannot_be_obtained() {
        // given
        var current = existingAvatar(PICTURE_URL, PNG, NOW.minus(MAX_AGE));

        // when
        refreshUserAvatar.refresh("alice", OTHER_PICTURE_URL);

        // then
        assertThat(fetcher.requests).containsExactly(OTHER_PICTURE_URL);
        assertThat(avatars.findByUsername("alice")).contains(current);
        assertThat(images.stored.keySet()).containsExactly(current.imageId());
        assertThat(operations).isEmpty();
    }

    @Test
    void should_delete_avatar_then_its_image_when_picture_claim_disappears() {
        // given
        var current = existingAvatar(PICTURE_URL, PNG, NOW);

        // when
        refreshUserAvatar.refresh("alice", null);

        // then
        assertThat(avatars.findByUsername("alice")).isEmpty();
        assertThat(images.stored).isEmpty();
        assertThat(operations).containsExactly("delete avatar alice", "delete image " + current.imageId());
        assertThat(fetcher.requests).isEmpty();
    }

    @Test
    void should_do_nothing_when_user_without_avatar_signs_in_without_picture() {
        // when
        refreshUserAvatar.refresh("alice", null);

        // then
        assertThat(operations).isEmpty();
        assertThat(fetcher.requests).isEmpty();
    }

    @Test
    void should_discard_fetched_picture_when_concurrent_refresh_stored_same_url_first() {
        // given
        var concurrentImage = image(PNG);
        fetcher.result = Optional.of(image(GIF));
        fetcher.duringFetch = () -> {
            clock.advance(Duration.ofSeconds(1));
            images.save(concurrentImage);
            avatars.save(UserAvatar.fromPicture("alice", concurrentImage.id(), PICTURE_URL, clock.instant()));
        };

        // when
        refreshUserAvatar.refresh("alice", PICTURE_URL);

        // then
        assertThat(avatars.findByUsername("alice"))
                .hasValueSatisfying(avatar -> assertThat(avatar.imageId()).isEqualTo(concurrentImage.id()));
        assertThat(images.stored.keySet()).containsExactly(concurrentImage.id());
    }

    @Test
    void should_read_directory_with_username_at_every_sign_in() {
        // when
        refreshUserAvatar.refresh("alice", null);

        // then
        assertThat(directory.requests).containsExactly("alice");
    }

    @Nested
    class DirectoryPhotoFound {

        @Test
        void should_store_directory_photo_without_fetching_picture_when_user_has_no_avatar() {
            // given
            var photo = image(JPEG);
            directory.result = DirectoryPhoto.found(photo);

            // when
            refreshUserAvatar.refresh("alice", PICTURE_URL);

            // then
            assertThat(avatars.findByUsername("alice")).contains(UserAvatar.fromDirectory("alice", photo.id(), NOW));
            assertThat(images.stored.keySet()).containsExactly(photo.id());
            assertThat(fetcher.requests).isEmpty();
        }

        @Test
        void should_replace_picture_avatar_and_delete_its_image_without_fetching_picture() {
            // given
            var previous = existingAvatar(PICTURE_URL, PNG, NOW);
            var photo = image(JPEG);
            directory.result = DirectoryPhoto.found(photo);

            // when
            refreshUserAvatar.refresh("alice", PICTURE_URL);

            // then
            assertThat(avatars.findByUsername("alice")).contains(UserAvatar.fromDirectory("alice", photo.id(), NOW));
            assertThat(operations)
                    .containsExactly(
                            "save image " + photo.id(), "save avatar alice", "delete image " + previous.imageId());
            assertThat(fetcher.requests).isEmpty();
        }

        @Test
        void should_keep_image_and_update_fetch_time_when_directory_photo_is_unchanged() {
            // given
            var current = existingDirectoryAvatar(JPEG, NOW.minusSeconds(3600));
            directory.result = DirectoryPhoto.found(image(JPEG));

            // when
            refreshUserAvatar.refresh("alice", PICTURE_URL);

            // then
            assertThat(avatars.findByUsername("alice")).contains(current.fetchedAgainAt(NOW));
            assertThat(images.stored.keySet()).containsExactly(current.imageId());
            assertThat(operations).containsExactly("save avatar alice");
            assertThat(fetcher.requests).isEmpty();
        }

        @Test
        void should_replace_image_and_delete_old_one_when_directory_photo_changed() {
            // given
            var current = existingDirectoryAvatar(JPEG, NOW.minusSeconds(3600));
            var photo = image(PNG);
            directory.result = DirectoryPhoto.found(photo);

            // when
            refreshUserAvatar.refresh("alice", null);

            // then
            assertThat(avatars.findByUsername("alice")).contains(UserAvatar.fromDirectory("alice", photo.id(), NOW));
            assertThat(images.stored.keySet()).containsExactly(photo.id());
            assertThat(operations)
                    .containsExactly(
                            "save image " + photo.id(), "save avatar alice", "delete image " + current.imageId());
        }
    }

    @Nested
    class DirectoryPhotoMissing {

        @Test
        void should_remove_directory_avatar_then_store_picture_when_picture_url_is_sent() {
            // given
            var current = existingDirectoryAvatar(JPEG, NOW.minusSeconds(60));
            var picture = image(GIF);
            fetcher.result = Optional.of(picture);

            // when
            refreshUserAvatar.refresh("alice", PICTURE_URL);

            // then
            assertThat(avatars.findByUsername("alice"))
                    .contains(UserAvatar.fromPicture("alice", picture.id(), PICTURE_URL, NOW));
            assertThat(images.stored.keySet()).containsExactly(picture.id());
            assertThat(operations)
                    .containsExactly(
                            "delete avatar alice",
                            "delete image " + current.imageId(),
                            "save image " + picture.id(),
                            "save avatar alice");
            assertThat(fetcher.requests).containsExactly(PICTURE_URL);
        }

        @Test
        void should_remove_directory_avatar_and_fetch_nothing_when_no_picture_url_is_sent() {
            // given
            var current = existingDirectoryAvatar(JPEG, NOW.minusSeconds(60));

            // when
            refreshUserAvatar.refresh("alice", null);

            // then
            assertThat(avatars.findByUsername("alice")).isEmpty();
            assertThat(images.stored).isEmpty();
            assertThat(operations).containsExactly("delete avatar alice", "delete image " + current.imageId());
            assertThat(fetcher.requests).isEmpty();
        }

        @Test
        void should_keep_fresh_picture_avatar_without_fetching() {
            // given
            var current = existingAvatar(PICTURE_URL, PNG, NOW.minusSeconds(60));

            // when
            refreshUserAvatar.refresh("alice", PICTURE_URL);

            // then
            assertThat(avatars.findByUsername("alice")).contains(current);
            assertThat(operations).isEmpty();
            assertThat(fetcher.requests).isEmpty();
        }
    }

    @Nested
    class DirectoryUnavailable {

        @BeforeEach
        void directoryIsUnavailable() {
            directory.result = DirectoryPhoto.UNAVAILABLE;
        }

        @Test
        void should_keep_directory_avatar_untouched_without_fetching_picture() {
            // given
            var current = existingDirectoryAvatar(JPEG, NOW.minusSeconds(60));
            fetcher.result = Optional.of(image(GIF));

            // when
            refreshUserAvatar.refresh("alice", PICTURE_URL);

            // then
            assertThat(avatars.findByUsername("alice")).contains(current);
            assertThat(images.stored.keySet()).containsExactly(current.imageId());
            assertThat(operations).isEmpty();
            assertThat(fetcher.requests).isEmpty();
        }

        @Test
        void should_store_picture_when_user_has_no_avatar() {
            // given
            var picture = image(GIF);
            fetcher.result = Optional.of(picture);

            // when
            refreshUserAvatar.refresh("alice", PICTURE_URL);

            // then
            assertThat(avatars.findByUsername("alice"))
                    .contains(UserAvatar.fromPicture("alice", picture.id(), PICTURE_URL, NOW));
            assertThat(fetcher.requests).containsExactly(PICTURE_URL);
        }

        @Test
        void should_discard_fetched_picture_when_concurrent_sign_in_stored_directory_photo_first() {
            // given
            var concurrentPhoto = image(JPEG);
            fetcher.result = Optional.of(image(GIF));
            fetcher.duringFetch = () -> {
                clock.advance(Duration.ofSeconds(1));
                images.save(concurrentPhoto);
                avatars.save(UserAvatar.fromDirectory("alice", concurrentPhoto.id(), clock.instant()));
            };

            // when
            refreshUserAvatar.refresh("alice", PICTURE_URL);

            // then
            assertThat(avatars.findByUsername("alice"))
                    .hasValueSatisfying(
                            avatar -> assertThat(avatar.isFromDirectory()).isTrue());
            assertThat(images.stored.keySet()).containsExactly(concurrentPhoto.id());
        }
    }

    private static final class StubDirectoryPhotoReader implements DirectoryPhotoReader {

        DirectoryPhoto result = DirectoryPhoto.MISSING;
        final List<String> requests = new ArrayList<>();

        @Override
        public DirectoryPhoto read(String username) {
            requests.add(username);
            return result;
        }
    }

    private static final class StubPictureFetcher implements PictureFetcher {

        Optional<Image> result = Optional.empty();
        Runnable duringFetch = () -> {};
        final List<String> requests = new ArrayList<>();

        @Override
        public Optional<Image> fetch(String pictureUrl) {
            requests.add(pictureUrl);
            duringFetch.run();
            return result;
        }
    }

    private static final class InMemoryAvatars implements UserAvatarRepository {

        private final Map<String, UserAvatar> avatars = new HashMap<>();
        private final List<String> operations;

        InMemoryAvatars(List<String> operations) {
            this.operations = operations;
        }

        @Override
        public Optional<UserAvatar> findByUsername(String username) {
            return Optional.ofNullable(avatars.get(username));
        }

        @Override
        public Optional<UserAvatar> findByUsernameForUpdate(String username) {
            return findByUsername(username);
        }

        @Override
        public UserAvatar save(UserAvatar avatar) {
            operations.add("save avatar " + avatar.username());
            avatars.put(avatar.username(), avatar);
            return avatar;
        }

        @Override
        public void delete(String username) {
            operations.add("delete avatar " + username);
            avatars.remove(username);
        }
    }

    private static final class InMemoryImages implements ImageRepository {

        final Map<ImageId, Image> stored = new HashMap<>();
        private final List<String> operations;

        InMemoryImages(List<String> operations) {
            this.operations = operations;
        }

        @Override
        public Image save(Image image) {
            operations.add("save image " + image.id());
            stored.put(image.id(), image);
            return image;
        }

        @Override
        public Optional<Image> findById(ImageId id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public void delete(ImageId id) {
            operations.add("delete image " + id);
            stored.remove(id);
        }
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
