package app.clanstats.collector.cocapi;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.MutableClock;
import app.clanstats.coc.Tag;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class CocApiClientTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private static final Tag TAG = new Tag("#2PQ0LY");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final MutableClock clock = new MutableClock(NOW);
    private final FakeTransport transport = new FakeTransport();
    private final List<Duration> sleeps = new ArrayList<>();
    private final ApiKey key = new ApiKey(1, "test-key");

    private CocApiClient client(int burst) {
        return client(burst, "https://api.example.test/v1");
    }

    private CocApiClient client(int burst, String baseUrl) {
        var keys = new ApiKeyPool(List.of(key), burst, 10.0, clock);
        return new CocApiClient(URI.create(baseUrl), keys, transport, sleeps::add, clock, Duration.ofSeconds(30), JSON);
    }

    @Test
    void player_requestsTheEncodedTagWithTheApiKey() throws Exception {
        transport.respond(200, "{}");

        client(10).player(TAG);

        assertThat(transport.requests()).singleElement().satisfies(request -> {
            assertThat(request.uri()).hasToString("https://api.example.test/v1/players/%232PQ0LY");
            assertThat(request.headers())
                    .containsEntry("Authorization", "Bearer test-key")
                    .containsEntry("Accept", "application/json");
        });
    }

    @Test
    void baseUrlWithTrailingSlashes_requestsWithoutEmptySegments() throws Exception {
        transport.respond(200, "{}");

        client(10, "https://api.example.test/v1///").player(TAG);

        assertThat(transport.requests())
                .extracting(request -> request.uri().getRawPath())
                .containsExactly("/v1/players/%232PQ0LY");
    }

    @Test
    void clanAndCurrentWar_requestTheirPaths() throws Exception {
        transport.respond(200, "{}").respond(200, "{}");
        var client = client(10);

        var clan = client.clan(TAG);
        var war = client.currentWar(TAG);

        assertThat(List.of(clan, war)).allMatch(ApiResponse.Success.class::isInstance);
        assertThat(transport.requests())
                .extracting(request -> request.uri().getRawPath())
                .containsExactly("/v1/clans/%232PQ0LY", "/v1/clans/%232PQ0LY/currentwar");
    }

    @Test
    void capitalRaids_requestsTheLatestTwoWeekends() throws Exception {
        transport.respond(200, "{}");

        client(10).capitalRaids(TAG);

        assertThat(transport.requests())
                .extracting(request ->
                        request.uri().getRawPath() + "?" + request.uri().getRawQuery())
                .containsExactly("/v1/clans/%232PQ0LY/capitalraidseasons?limit=2");
    }

    @Test
    void leagueGroupAndLeagueWar_requestTheirPaths() throws Exception {
        transport.respond(200, "{}").respond(200, "{}");
        var client = client(10);

        var group = client.leagueGroup(TAG);
        var war = client.leagueWar(new Tag("#2Y0JQ8"));

        assertThat(List.of(group, war)).allMatch(ApiResponse.Success.class::isInstance);
        assertThat(transport.requests())
                .extracting(request -> request.uri().getRawPath())
                .containsExactly("/v1/clans/%232PQ0LY/currentwar/leaguegroup", "/v1/clanwarleagues/wars/%232Y0JQ8");
    }

    @Test
    void success_returnsTheBodyAndTheCacheExpiry() throws Exception {
        transport.respond(200, "{\"tag\":\"#2PQ0LY\"}", Map.of("cache-control", "public, max-age=600"));

        var response = client(10).player(TAG);

        assertThat(response)
                .isEqualTo(new ApiResponse.Success(200, "{\"tag\":\"#2PQ0LY\"}", NOW, NOW.plusSeconds(600)));
    }

    @Test
    void success_withoutCacheHeader_hasNoExpiry() throws Exception {
        transport.respond(200, "{}");

        var response = client(10).player(TAG);

        assertThat(response).isEqualTo(new ApiResponse.Success(200, "{}", NOW, null));
    }

    @Test
    void notFound_isReportedAsNotFound() throws Exception {
        transport.respondWithFixture(404, "error-not-found.json");

        assertThat(client(10).player(TAG)).isEqualTo(new ApiResponse.NotFound(NOW));
    }

    @Test
    void forbiddenPrivateResource_isReportedAsAccessDenied() throws Exception {
        transport.respondWithFixture(403, "error-private-war-log.json");

        assertThat(client(10).currentWar(TAG)).isEqualTo(new ApiResponse.AccessDenied(NOW, "accessDenied"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"error-invalid-ip.json", "error-invalid-authorization.json"})
    void forbiddenBecauseOfTheKey_isReportedAsInvalidKey(String fixture) throws Exception {
        transport.respondWithFixture(403, fixture);

        assertThat(client(10).player(TAG)).isEqualTo(new ApiResponse.InvalidKey(key.index()));
    }

    @Test
    void forbiddenWithoutJsonBody_isReportedAsAccessDenied() throws Exception {
        transport.respond(403, "<html>Forbidden</html>");

        assertThat(client(10).player(TAG)).isEqualTo(new ApiResponse.AccessDenied(NOW, ""));
    }

    @Test
    void throttled_pausesTheKeyForTheDefaultBackoff() throws Exception {
        transport.respondWithFixture(429, "error-throttled.json").respond(200, "{}");
        var client = client(10);

        var response = client.player(TAG);
        client.player(TAG);

        assertThat(response).isEqualTo(new ApiResponse.Throttled(Duration.ofSeconds(30)));
        assertThat(sleeps).containsExactly(Duration.ofSeconds(30));
    }

    @Test
    void throttled_withRetryAfter_pausesTheKeyForThatLong() throws Exception {
        transport.respond(429, "{}", Map.of("retry-after", "5"));

        assertThat(client(10).player(TAG)).isEqualTo(new ApiResponse.Throttled(Duration.ofSeconds(5)));
    }

    @Test
    void maintenance_isReportedAsMaintenance() throws Exception {
        transport.respondWithFixture(503, "error-maintenance.json");

        assertThat(client(10).player(TAG)).isEqualTo(new ApiResponse.Maintenance());
    }

    @ParameterizedTest
    @ValueSource(ints = {500, 502, 504})
    void serverError_isReportedWithItsStatus(int status) throws Exception {
        transport.respondWithFixture(status, "error-server.json");

        assertThat(client(10).player(TAG)).isEqualTo(new ApiResponse.ServerError(status));
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 405, 418})
    void otherClientError_isReportedAsBadRequest(int status) throws Exception {
        transport.respondWithFixture(status, "error-bad-request.json");

        assertThat(client(10).player(TAG)).isEqualTo(new ApiResponse.BadRequest(status, "badRequest"));
    }

    @Test
    void timeout_isReportedAsTimeout() throws Exception {
        transport.fail(new HttpTimeoutException("request timed out"));

        assertThat(client(10).player(TAG)).isEqualTo(new ApiResponse.Timeout());
    }

    @Test
    void networkFailure_isReportedWithItsMessage() throws Exception {
        transport.fail(new IOException("Connection reset"));

        assertThat(client(10).player(TAG)).isEqualTo(new ApiResponse.NetworkError("Connection reset"));
    }

    @Test
    void request_whenTheKeyIsExhausted_waitsForTheNextSlot() throws Exception {
        transport.respond(200, "{}").respond(200, "{}");
        var client = client(1);

        client.player(TAG);
        client.player(TAG);

        assertThat(sleeps).containsExactly(Duration.ofMillis(100));
    }

    @Test
    void request_withAvailableKey_doesNotWait() throws Exception {
        transport.respond(200, "{}");

        client(1).player(TAG);

        assertThat(sleeps).isEmpty();
    }
}
