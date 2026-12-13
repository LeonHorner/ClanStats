package app.clanstats.collector.cocapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.clanstats.clans.Tag;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** The JDK transport against a local stub server; no request leaves the machine. */
class JdkHttpTransportIT {

    private final Map<String, String> receivedHeaders = new ConcurrentHashMap<>();
    private final CountDownLatch release = new CountDownLatch(1);
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/players/", exchange -> {
            receivedHeaders.put("authorization", exchange.getRequestHeaders().getFirst("Authorization"));
            receivedHeaders.put("path", exchange.getRequestURI().getRawPath());
            exchange.getResponseHeaders().add("Cache-Control", "public, max-age=600");
            respond(exchange, 200, "{\"tag\":\"#2PQ0LY\"}");
        });
        server.createContext("/v1/slow", exchange -> {
            awaitRelease();
            respond(exchange, 200, "{}");
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        release.countDown();
        server.stop(0);
    }

    @Test
    void get_returnsStatusLowerCaseHeadersAndBody() throws Exception {
        var transport = new JdkHttpTransport(Duration.ofSeconds(2), Duration.ofSeconds(2));

        var response = transport.get(uri("/v1/players/%232PQ0LY"), Map.of("Authorization", "Bearer local-key"));

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.header("Cache-Control")).isEqualTo("public, max-age=600");
        assertThat(response.body()).isEqualTo("{\"tag\":\"#2PQ0LY\"}");
        assertThat(receivedHeaders).containsEntry("authorization", "Bearer local-key");
    }

    @Test
    void get_withoutResponseInTime_throwsTimeout() {
        var transport = new JdkHttpTransport(Duration.ofSeconds(2), Duration.ofMillis(200));

        assertThatThrownBy(() -> transport.get(uri("/v1/slow"), Map.of())).isInstanceOf(HttpTimeoutException.class);
    }

    @Test
    void client_overHttp_returnsTheTypedResponse() throws Exception {
        Instant now = Instant.parse("2026-12-13T12:00:00Z");
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);
        var client = new CocApiClient(
                uri("/v1"),
                new ApiKeyPool(List.of(new ApiKey(1, "local-key")), 1, 10.0, clock),
                new JdkHttpTransport(Duration.ofSeconds(2), Duration.ofSeconds(2)),
                duration -> {},
                clock,
                Duration.ofSeconds(30),
                JsonMapper.builder().build());

        var response = client.player(Tag.parse("#2PQ0LY"));

        assertThat(response)
                .isEqualTo(new ApiResponse.Success(200, "{\"tag\":\"#2PQ0LY\"}", now, now.plusSeconds(600)));
        assertThat(receivedHeaders).containsEntry("path", "/v1/players/%232PQ0LY");
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + server.getAddress().getPort() + path);
    }

    private void awaitRelease() {
        try {
            release.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (var out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
