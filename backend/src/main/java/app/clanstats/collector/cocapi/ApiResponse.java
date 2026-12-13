package app.clanstats.collector.cocapi;

import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** The typed result of a Clash of Clans API request. */
public sealed interface ApiResponse {

    /**
     * The requested resource. The API returns the same data until {@code expiresAt} (from
     * {@code Cache-Control: max-age}), if known.
     */
    record Success(
            int status,
            String body,
            Instant fetchedAt,
            @Nullable Instant expiresAt) implements ApiResponse {

        @Override
        public String toString() {
            return "Success[status=" + status + ", fetchedAt=" + fetchedAt + ", expiresAt=" + expiresAt + "]";
        }
    }

    /** The tag does not exist (404). */
    record NotFound(Instant fetchedAt) implements ApiResponse {}

    /** The resource is not public, for example a private war log (403). */
    record AccessDenied(Instant fetchedAt, String reason) implements ApiResponse {}

    /** The API key is invalid or not allowed from this IP address (403). Needs operator action. */
    record InvalidKey(int keyIndex) implements ApiResponse {}

    /** Too many requests (429); the key is paused for {@code retryAfter}. */
    record Throttled(Duration retryAfter) implements ApiResponse {}

    /** The API is down for maintenance (503). */
    record Maintenance() implements ApiResponse {}

    /** The API failed (5xx other than 503); retry later. */
    record ServerError(int status) implements ApiResponse {}

    /** The request was rejected as invalid (4xx other than 403, 404 and 429): a bug, do not retry. */
    record BadRequest(int status, String reason) implements ApiResponse {}

    /** No response within the request timeout. */
    record Timeout() implements ApiResponse {}

    /** The connection failed. */
    record NetworkError(String message) implements ApiResponse {}
}
