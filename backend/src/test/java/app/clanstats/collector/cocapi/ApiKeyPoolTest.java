package app.clanstats.collector.cocapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.clanstats.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ApiKeyPoolTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-13T12:00:00Z"));
    private final ApiKey first = new ApiKey(1, "first-secret");
    private final ApiKey second = new ApiKey(2, "second-secret");

    @Test
    void reserve_withOneKey_usesIt() {
        var pool = new ApiKeyPool(List.of(first), 1, 10.0, clock);

        assertThat(pool.reserve()).isEqualTo(new ApiKeyPool.Reservation(first, Duration.ZERO));
    }

    @Test
    void reserve_spreadsRequestsOverAllKeys() {
        var pool = new ApiKeyPool(List.of(first, second), 1, 10.0, clock);

        var reservations = List.of(pool.reserve(), pool.reserve());

        assertThat(reservations)
                .containsExactlyInAnyOrder(
                        new ApiKeyPool.Reservation(first, Duration.ZERO),
                        new ApiKeyPool.Reservation(second, Duration.ZERO));
    }

    @Test
    void reserve_whenAllKeysAreExhausted_waitsForTheEarliestKey() {
        var pool = new ApiKeyPool(List.of(first, second), 1, 10.0, clock);
        pool.reserve();
        pool.reserve();

        assertThat(pool.reserve().waitTime()).isEqualTo(Duration.ofMillis(100));
    }

    @Test
    void reserve_avoidsAPausedKey() {
        var pool = new ApiKeyPool(List.of(first, second), 5, 10.0, clock);

        pool.pause(first, Duration.ofSeconds(30));

        assertThat(pool.reserve()).isEqualTo(new ApiKeyPool.Reservation(second, Duration.ZERO));
    }

    @Test
    void constructor_withoutKeys_isRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ApiKeyPool(List.of(), 1, 10.0, clock));
    }

    @Test
    void available_addsUpAllKeys() {
        var pool = new ApiKeyPool(List.of(first, second), 3, 10.0, clock);
        pool.reserve();

        assertThat(pool.available()).isEqualTo(5);
    }
}
