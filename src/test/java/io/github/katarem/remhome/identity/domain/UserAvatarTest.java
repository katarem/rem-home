package io.github.katarem.remhome.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.katarem.remhome.identity.domain.UserAvatar.Refresh;
import io.github.katarem.remhome.identity.domain.UserAvatar.Source;
import io.github.katarem.remhome.media.domain.ImageId;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class UserAvatarTest {

    private static final String PICTURE_URL = "https://auth.example.com/avatars/alice.png";
    private static final Instant FETCHED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Duration MAX_AGE = Duration.ofHours(24);

    private static UserAvatar avatarFrom(String sourceUrl) {
        return UserAvatar.fromPicture("alice", ImageId.generate(), sourceUrl, FETCHED_AT);
    }

    private static UserAvatar directoryAvatar() {
        return UserAvatar.fromDirectory("alice", ImageId.generate(), FETCHED_AT);
    }

    @Nested
    class DirectorySource {

        @Test
        void should_create_directory_avatar_without_source_url() {
            var avatar = directoryAvatar();

            assertThat(avatar.source()).isEqualTo(Source.DIRECTORY);
            assertThat(avatar.sourceUrl()).isNull();
            assertThat(avatar.isFromDirectory()).isTrue();
        }

        @Test
        void should_reject_directory_avatar_with_source_url() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() ->
                            new UserAvatar("alice", ImageId.generate(), Source.DIRECTORY, PICTURE_URL, FETCHED_AT));
        }

        @Test
        void should_reject_picture_avatar_without_source_url() {
            assertThatIllegalArgumentException()
                    .isThrownBy(
                            () -> new UserAvatar("alice", ImageId.generate(), Source.PICTURE_URL, null, FETCHED_AT));
        }

        @Test
        void should_not_be_from_any_picture_url() {
            assertThat(directoryAvatar().isFrom(PICTURE_URL)).isFalse();
            assertThat(avatarFrom(PICTURE_URL).isFromDirectory()).isFalse();
        }

        @Test
        void should_keep_source_when_fetched_again() {
            var later = FETCHED_AT.plusSeconds(60);

            assertThat(directoryAvatar().fetchedAgainAt(later))
                    .satisfies(avatar -> assertThat(avatar.source()).isEqualTo(Source.DIRECTORY))
                    .satisfies(avatar -> assertThat(avatar.fetchedAt()).isEqualTo(later));
        }

        @Test
        void should_fetch_picture_when_avatar_is_from_directory() {
            assertThat(UserAvatar.refreshFor(directoryAvatar(), PICTURE_URL, FETCHED_AT, MAX_AGE))
                    .isEqualTo(Refresh.FETCH);
        }

        @Test
        void should_remove_directory_avatar_when_picture_claim_is_absent() {
            assertThat(UserAvatar.refreshFor(directoryAvatar(), null, FETCHED_AT, MAX_AGE))
                    .isEqualTo(Refresh.REMOVE);
        }
    }

    @Nested
    class RefreshDecision {

        @Test
        void should_remove_avatar_when_picture_claim_is_absent() {
            assertThat(UserAvatar.refreshFor(avatarFrom(PICTURE_URL), null, FETCHED_AT, MAX_AGE))
                    .isEqualTo(Refresh.REMOVE);
        }

        @Test
        void should_remove_avatar_when_picture_claim_is_invalid() {
            assertThat(UserAvatar.refreshFor(
                            avatarFrom(PICTURE_URL), "ftp://auth.example.com/a.png", FETCHED_AT, MAX_AGE))
                    .isEqualTo(Refresh.REMOVE);
        }

        @Test
        void should_do_nothing_when_picture_claim_is_absent_and_user_has_no_avatar() {
            assertThat(UserAvatar.refreshFor(null, null, FETCHED_AT, MAX_AGE)).isEqualTo(Refresh.KEEP);
        }

        @Test
        void should_fetch_when_user_has_no_avatar() {
            assertThat(UserAvatar.refreshFor(null, PICTURE_URL, FETCHED_AT, MAX_AGE))
                    .isEqualTo(Refresh.FETCH);
        }

        @Test
        void should_fetch_when_picture_url_changed() {
            assertThat(UserAvatar.refreshFor(
                            avatarFrom(PICTURE_URL), "https://auth.example.com/avatars/new.png", FETCHED_AT, MAX_AGE))
                    .isEqualTo(Refresh.FETCH);
        }

        @Test
        void should_fetch_when_avatar_is_older_than_max_age() {
            assertThat(UserAvatar.refreshFor(avatarFrom(PICTURE_URL), PICTURE_URL, FETCHED_AT.plus(MAX_AGE), MAX_AGE))
                    .isEqualTo(Refresh.FETCH);
        }

        @Test
        void should_keep_avatar_when_picture_url_is_unchanged_and_fresh() {
            var now = FETCHED_AT.plus(MAX_AGE).minusSeconds(1);

            assertThat(UserAvatar.refreshFor(avatarFrom(PICTURE_URL), PICTURE_URL, now, MAX_AGE))
                    .isEqualTo(Refresh.KEEP);
        }
    }

    @Nested
    class SourceUrl {

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "https://auth.example.com/avatars/alice.png",
                    "http://192.168.1.20:8080/a.png?size=64",
                    "https://[fd00::1]/a.png"
                })
        void should_accept_absolute_http_urls(String url) {
            assertThat(UserAvatar.isValidSourceUrl(url)).isTrue();
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(
                strings = {
                    "ftp://auth.example.com/a.png",
                    "javascript:alert(1)",
                    "file:/etc/passwd",
                    "data:image/png;base64,AAAA",
                    "/avatars/alice.png",
                    "https://user:secret@auth.example.com/a.png",
                    "https://user@auth.example.com/a.png",
                    "HTTPS://auth.example.com/a.png",
                    "https://auth.example.com/a b.png",
                    "https:///a.png"
                })
        void should_reject_other_urls(String url) {
            assertThat(UserAvatar.isValidSourceUrl(url)).isFalse();
        }

        @Test
        void should_reject_urls_longer_than_2048_characters() {
            var prefix = "https://auth.example.com/";
            var atLimit = prefix + "a".repeat(UserAvatar.MAX_SOURCE_URL_LENGTH - prefix.length());

            assertThat(UserAvatar.isValidSourceUrl(atLimit)).isTrue();
            assertThat(UserAvatar.isValidSourceUrl(atLimit + "a")).isFalse();
        }

        @Test
        void should_not_create_avatar_with_invalid_source_url() {
            assertThatIllegalArgumentException().isThrownBy(() -> avatarFrom("ftp://auth.example.com/a.png"));
        }
    }
}
