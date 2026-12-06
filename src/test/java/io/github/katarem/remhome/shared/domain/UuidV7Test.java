package io.github.katarem.remhome.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class UuidV7Test {

    @Test
    void should_have_version_7_and_rfc_variant_when_generated() {
        // when
        UUID uuid = UuidV7.generate();

        // then
        assertThat(uuid.version()).isEqualTo(7);
        assertThat(uuid.variant()).isEqualTo(2);
    }

    @Test
    void should_embed_clock_millis_in_first_48_bits_when_generated() {
        // given
        Instant now = Instant.parse("2026-12-05T10:15:30.123Z");
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);

        // when
        UUID uuid = UuidV7.generate(clock);

        // then
        assertThat(uuid.getMostSignificantBits() >>> 16).isEqualTo(now.toEpochMilli());
    }

    @Test
    void should_sort_by_creation_time_when_generated_in_different_milliseconds() {
        // given
        Instant earlier = Instant.parse("2026-12-05T10:15:30.123Z");
        Instant later = earlier.plusMillis(1);

        // when
        UUID first = UuidV7.generate(Clock.fixed(earlier, ZoneOffset.UTC));
        UUID second = UuidV7.generate(Clock.fixed(later, ZoneOffset.UTC));

        // then
        assertThat(first.toString()).isLessThan(second.toString());
    }

    @Test
    void should_be_unique_when_generated_in_the_same_millisecond() {
        // given
        Clock clock = Clock.fixed(Instant.parse("2026-12-05T10:15:30.123Z"), ZoneOffset.UTC);

        // when
        var uuids = new HashSet<UUID>();
        IntStream.range(0, 10_000).forEach(i -> uuids.add(UuidV7.generate(clock)));

        // then
        assertThat(uuids).hasSize(10_000);
    }

    @Test
    void should_reject_timestamp_when_before_unix_epoch() {
        // given
        Clock clock = Clock.fixed(Instant.parse("1969-12-31T23:59:59Z"), ZoneOffset.UTC);

        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> UuidV7.generate(clock));
    }
}
