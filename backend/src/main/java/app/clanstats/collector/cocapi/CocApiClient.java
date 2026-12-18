package app.clanstats.collector.cocapi;

import app.clanstats.coc.Tag;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Client for the official Clash of Clans API. Every request waits for a free slot of one of the
 * configured API keys and returns a typed {@link ApiResponse} instead of throwing. Thread-safe.
 */
public final class CocApiClient implements CocApi {

    private static final Logger log = LoggerFactory.getLogger(CocApiClient.class);

    private final String baseUrl;
    private final ApiKeyPool keys;
    private final HttpTransport transport;
    private final Sleeper sleeper;
    private final Clock clock;
    private final Duration throttleBackoff;
    private final JsonMapper json;

    CocApiClient(
            URI baseUrl,
            ApiKeyPool keys,
            HttpTransport transport,
            Sleeper sleeper,
            Clock clock,
            Duration throttleBackoff,
            JsonMapper json) {
        this.baseUrl = withoutTrailingSlashes(baseUrl.toString());
        this.keys = keys;
        this.transport = transport;
        this.sleeper = sleeper;
        this.clock = clock;
        this.throttleBackoff = throttleBackoff;
        this.json = json;
    }

    @Override
    public ApiResponse clan(Tag tag) throws InterruptedException {
        return get("/clans/" + tag.urlEncoded());
    }

    @Override
    public ApiResponse player(Tag tag) throws InterruptedException {
        return get("/players/" + tag.urlEncoded());
    }

    @Override
    public ApiResponse currentWar(Tag tag) throws InterruptedException {
        return get("/clans/" + tag.urlEncoded() + "/currentwar");
    }

    @Override
    public ApiResponse leagueGroup(Tag clanTag) throws InterruptedException {
        return get("/clans/" + clanTag.urlEncoded() + "/currentwar/leaguegroup");
    }

    @Override
    public ApiResponse leagueWar(Tag warTag) throws InterruptedException {
        return get("/clanwarleagues/wars/" + warTag.urlEncoded());
    }

    /** The current and the previous weekend, so that the final state of an ended weekend is seen. */
    @Override
    public ApiResponse capitalRaids(Tag clanTag) throws InterruptedException {
        return get("/clans/" + clanTag.urlEncoded() + "/capitalraidseasons?limit=2");
    }

    private ApiResponse get(String path) throws InterruptedException {
        var reservation = keys.reserve();
        if (reservation.waitTime().isPositive()) {
            sleeper.sleep(reservation.waitTime());
        }
        ApiKey key = reservation.key();
        try {
            var response = transport.get(
                    URI.create(baseUrl + path),
                    Map.of("Authorization", key.authorizationHeader(), "Accept", "application/json"));
            log.debug("GET {} returned {} using {}", path, response.status(), key);
            return classify(response, key);
        } catch (HttpTimeoutException e) {
            log.debug("GET {} timed out using {}", path, key);
            return new ApiResponse.Timeout();
        } catch (IOException e) {
            log.debug("GET {} failed using {}: {}", path, key, e.getMessage());
            return new ApiResponse.NetworkError(String.valueOf(e.getMessage()));
        }
    }

    private ApiResponse classify(HttpTransport.RawResponse response, ApiKey key) {
        Instant now = clock.instant();
        int status = response.status();
        return switch (status) {
            case 200 -> success(response, now);
            case 404 -> new ApiResponse.NotFound(now);
            case 403 -> forbidden(response, key, now);
            case 429 -> throttled(response, key);
            case 503 -> new ApiResponse.Maintenance();
            default ->
                status >= 500
                        ? new ApiResponse.ServerError(status)
                        : new ApiResponse.BadRequest(status, error(response).reason());
        };
    }

    private static ApiResponse success(HttpTransport.RawResponse response, Instant now) {
        Instant expiresAt = CacheControl.maxAge(response.header("cache-control"))
                .map(now::plus)
                .orElse(null);
        return new ApiResponse.Success(response.status(), response.body(), now, expiresAt);
    }

    private ApiResponse forbidden(HttpTransport.RawResponse response, ApiKey key, Instant now) {
        var error = error(response);
        // A wrong key or source IP address and a private resource both return 403 (verify the reasons).
        if (error.reason().equals("accessDenied.invalidIp") || error.message().startsWith("Invalid authorization")) {
            log.error("The Clash of Clans API rejected {}: {}", key, error.reason());
            return new ApiResponse.InvalidKey(key.index());
        }
        return new ApiResponse.AccessDenied(now, error.reason());
    }

    private ApiResponse throttled(HttpTransport.RawResponse response, ApiKey key) {
        Duration retryAfter = retryAfter(response.header("retry-after"));
        keys.pause(key, retryAfter);
        log.warn("The Clash of Clans API throttled {}; pausing it for {}", key, retryAfter);
        return new ApiResponse.Throttled(retryAfter);
    }

    private Duration retryAfter(@Nullable String header) {
        if (header != null && header.strip().matches("\\d{1,6}")) {
            return Duration.ofSeconds(Long.parseLong(header.strip()));
        }
        return throttleBackoff;
    }

    private record ErrorBody(String reason, String message) {}

    private ErrorBody error(HttpTransport.RawResponse response) {
        try {
            JsonNode body = json.readTree(response.body());
            return new ErrorBody(
                    body.path("reason").asString(""), body.path("message").asString(""));
        } catch (JacksonException e) {
            return new ErrorBody("", "");
        }
    }

    /** A loop instead of the expression {@code /+$}, which backtracks over every run of slashes. */
    private static String withoutTrailingSlashes(String url) {
        int end = url.length();
        while (end > 0 && url.charAt(end - 1) == '/') {
            end--;
        }
        return url.substring(0, end);
    }
}
