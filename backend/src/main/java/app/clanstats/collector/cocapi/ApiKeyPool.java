package app.clanstats.collector.cocapi;

import java.time.Clock;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Spreads requests over all configured API keys, each limited by its own token bucket. */
final class ApiKeyPool {

    /** A reserved request slot: the key to use and how long to wait before sending the request. */
    record Reservation(ApiKey key, Duration waitTime) {}

    private final Map<ApiKey, TokenBucket> buckets = new LinkedHashMap<>();

    ApiKeyPool(List<ApiKey> keys, int burst, double requestsPerSecond, Clock clock) {
        if (keys.isEmpty()) {
            throw new IllegalArgumentException("At least one API key is required");
        }
        keys.forEach(key -> buckets.put(key, new TokenBucket(burst, requestsPerSecond, clock)));
    }

    /** Reserves a slot on the key that becomes available first. */
    synchronized Reservation reserve() {
        var earliest = buckets.entrySet().stream()
                .min(Comparator.comparing(entry -> entry.getValue().nextAvailable()))
                .orElseThrow();
        return new Reservation(earliest.getKey(), earliest.getValue().reserve());
    }

    /** Requests that could be sent now without waiting, over all keys: the remaining rate budget. */
    synchronized int available() {
        return buckets.values().stream().mapToInt(TokenBucket::available).sum();
    }

    /** Stops using a key for the given duration, for example after the API throttled it. */
    synchronized void pause(ApiKey key, Duration duration) {
        var bucket = buckets.get(key);
        if (bucket != null) {
            bucket.pauseFor(duration);
        }
    }
}
