package io.github.katarem.remhome.shared.domain;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;

/**
 * Generates time-ordered UUIDs (version 7, RFC 9562): a 48-bit Unix timestamp in milliseconds followed by random
 * bits. Identifiers created in different milliseconds sort by creation time, which keeps primary key indexes
 * compact.
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long MAX_TIMESTAMP_MILLIS = (1L << 48) - 1;
    private static final long VERSION_BITS = 0x7L << 12;
    private static final long RAND_A_MASK = 0xFFFL;
    private static final long VARIANT_BITS = 0x8000_0000_0000_0000L;
    private static final long RAND_B_MASK = 0x3FFF_FFFF_FFFF_FFFFL;

    private UuidV7() {}

    public static UUID generate() {
        return generate(Clock.systemUTC());
    }

    public static UUID generate(Clock clock) {
        long timestampMillis = clock.millis();
        if (timestampMillis < 0 || timestampMillis > MAX_TIMESTAMP_MILLIS) {
            throw new IllegalArgumentException(
                    "Timestamp out of the UUIDv7 range (48-bit Unix milliseconds): " + timestampMillis);
        }
        long mostSignificantBits = (timestampMillis << 16) | VERSION_BITS | (RANDOM.nextLong() & RAND_A_MASK);
        long leastSignificantBits = VARIANT_BITS | (RANDOM.nextLong() & RAND_B_MASK);
        return new UUID(mostSignificantBits, leastSignificantBits);
    }
}
