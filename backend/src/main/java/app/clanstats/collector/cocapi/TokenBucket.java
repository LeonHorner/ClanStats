package app.clanstats.collector.cocapi;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Limits the request rate of one API key: allows bursts of up to {@code capacity} requests and a
 * sustained rate of {@code tokensPerSecond}. Implemented as a generic cell rate algorithm, which
 * tracks the theoretical arrival time of the next request instead of a token count.
 */
final class TokenBucket {

    private final Duration interval;
    private final Duration burst;
    private final Clock clock;
    private Instant theoreticalArrival;
    private Instant pausedUntil;

    TokenBucket(int capacity, double tokensPerSecond, Clock clock) {
        if (capacity < 1 || !(tokensPerSecond > 0)) {
            throw new IllegalArgumentException("Capacity and rate must be positive");
        }
        this.interval = Duration.ofNanos(Math.round(1_000_000_000 / tokensPerSecond));
        this.burst = interval.multipliedBy(capacity);
        this.clock = clock;
        this.theoreticalArrival = clock.instant();
        this.pausedUntil = clock.instant();
    }

    /** Reserves a request slot and returns how long the caller has to wait before using it. */
    synchronized Duration reserve() {
        Instant now = clock.instant();
        Instant next = later(theoreticalArrival, now).plus(interval);
        theoreticalArrival = next;
        return waitUntil(next, now);
    }

    /** Returns how long a reservation made now would have to wait, without reserving. */
    synchronized Duration nextAvailable() {
        Instant now = clock.instant();
        return waitUntil(later(theoreticalArrival, now).plus(interval), now);
    }

    /** Returns how many requests could be sent now without waiting. */
    synchronized int available() {
        Instant now = clock.instant();
        if (pausedUntil.isAfter(now)) {
            return 0;
        }
        Duration unused = Duration.between(later(theoreticalArrival, now), now.plus(burst));
        return (int) Math.max(0, unused.toNanos() / interval.toNanos());
    }

    /** Blocks all reservations for the given duration, for example after the API throttled the key. */
    synchronized void pauseFor(Duration duration) {
        pausedUntil = later(pausedUntil, clock.instant().plus(duration));
    }

    private Duration waitUntil(Instant next, Instant now) {
        Duration forTokens = Duration.between(now, next.minus(burst));
        Duration forPause = Duration.between(now, pausedUntil);
        Duration wait = forTokens.compareTo(forPause) >= 0 ? forTokens : forPause;
        return wait.isNegative() ? Duration.ZERO : wait;
    }

    private static Instant later(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }
}
