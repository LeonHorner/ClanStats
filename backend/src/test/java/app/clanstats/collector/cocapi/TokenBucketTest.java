package app.clanstats.collector.cocapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.clanstats.MutableClock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TokenBucketTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-13T12:00:00Z"));

    @Test
    void reserve_withinCapacity_needsNoWait() {
        var bucket = new TokenBucket(3, 10.0, clock);

        assertThat(bucket.reserve()).isZero();
        assertThat(bucket.reserve()).isZero();
        assertThat(bucket.reserve()).isZero();
    }

    @Test
    void reserve_beyondCapacity_waitsForTheNextToken() {
        var bucket = new TokenBucket(2, 10.0, clock);
        bucket.reserve();
        bucket.reserve();

        assertThat(bucket.reserve()).isEqualTo(Duration.ofMillis(100));
        assertThat(bucket.reserve()).isEqualTo(Duration.ofMillis(200));
    }

    @Test
    void reserve_afterTimePasses_usesRefilledTokens() {
        var bucket = new TokenBucket(1, 10.0, clock);
        bucket.reserve();

        clock.advance(Duration.ofMillis(100));

        assertThat(bucket.reserve()).isZero();
    }

    @Test
    void reserve_justBeforeRefill_waitsForTheRemainder() {
        var bucket = new TokenBucket(1, 10.0, clock);
        bucket.reserve();

        clock.advance(Duration.ofMillis(99));

        assertThat(bucket.reserve()).isEqualTo(Duration.ofMillis(1));
    }

    @Test
    void refill_neverExceedsCapacity() {
        var bucket = new TokenBucket(2, 10.0, clock);

        clock.advance(Duration.ofHours(1));

        assertThat(bucket.reserve()).isZero();
        assertThat(bucket.reserve()).isZero();
        assertThat(bucket.reserve()).isEqualTo(Duration.ofMillis(100));
    }

    @Test
    void pauseFor_delaysReservationsEvenWithTokensLeft() {
        var bucket = new TokenBucket(5, 10.0, clock);

        bucket.pauseFor(Duration.ofSeconds(30));

        assertThat(bucket.reserve()).isEqualTo(Duration.ofSeconds(30));
    }

    @Test
    void pauseFor_endsAfterItsDuration() {
        var bucket = new TokenBucket(5, 10.0, clock);
        bucket.pauseFor(Duration.ofSeconds(30));

        clock.advance(Duration.ofSeconds(30));

        assertThat(bucket.reserve()).isZero();
    }

    @Test
    void pauseFor_neverShortensALongerPause() {
        var bucket = new TokenBucket(5, 10.0, clock);
        bucket.pauseFor(Duration.ofSeconds(30));

        bucket.pauseFor(Duration.ofSeconds(10));

        assertThat(bucket.reserve()).isEqualTo(Duration.ofSeconds(30));
    }

    @Test
    void nextAvailable_reportsTheWaitWithoutReserving() {
        var bucket = new TokenBucket(1, 10.0, clock);

        assertThat(bucket.nextAvailable()).isZero();
        assertThat(bucket.nextAvailable()).isZero();
        bucket.reserve();
        assertThat(bucket.nextAvailable()).isEqualTo(Duration.ofMillis(100));
    }

    @ParameterizedTest
    @CsvSource({"0, 10.0", "-1, 10.0", "1, 0.0", "1, -0.5"})
    void constructor_withoutPositiveCapacityAndRate_isRejected(int capacity, double rate) {
        assertThatIllegalArgumentException().isThrownBy(() -> new TokenBucket(capacity, rate, clock));
    }
}
