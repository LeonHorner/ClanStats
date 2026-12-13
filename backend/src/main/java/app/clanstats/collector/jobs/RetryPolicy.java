package app.clanstats.collector.jobs;

import app.clanstats.collector.cocapi.ApiResponse;
import java.time.Duration;
import java.time.Instant;

/** Decides when a failed fetch is attempted again. */
final class RetryPolicy {

    // 2^20 times the base delay exceeds any sensible maximum; prevents overflow for large attempt counts.
    private static final int MAX_DOUBLINGS = 20;

    private final CollectorProperties properties;

    RetryPolicy(CollectorProperties properties) {
        this.properties = properties;
    }

    /**
     * Returns the time of the next attempt.
     *
     * @param attempts failed attempts so far, including this one
     */
    Instant nextAttempt(ApiResponse failure, int attempts, Instant now) {
        return now.plus(delay(failure, attempts));
    }

    private Duration delay(ApiResponse failure, int attempts) {
        return switch (failure) {
            case ApiResponse.Timeout t -> backoff(attempts);
            case ApiResponse.NetworkError e -> backoff(attempts);
            case ApiResponse.ServerError e -> backoff(attempts);
            case ApiResponse.Throttled throttled -> throttled.retryAfter();
            case ApiResponse.Maintenance m -> properties.maintenanceDelay();
            case ApiResponse.InvalidKey k -> properties.maintenanceDelay();
            case ApiResponse.NotFound n -> properties.unavailableDelay();
            case ApiResponse.AccessDenied d -> properties.unavailableDelay();
            case ApiResponse.BadRequest b -> properties.unavailableDelay();
            case ApiResponse.Success s -> throw new IllegalArgumentException("A successful response is not a failure");
        };
    }

    private Duration backoff(int attempts) {
        int doublings = Math.clamp(attempts - 1L, 0, MAX_DOUBLINGS);
        Duration delay = properties.retryBase().multipliedBy(1L << doublings);
        return delay.compareTo(properties.retryMax()) > 0 ? properties.retryMax() : delay;
    }
}
