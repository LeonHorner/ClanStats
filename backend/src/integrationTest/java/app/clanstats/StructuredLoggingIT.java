package app.clanstats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StructuredLoggingIT {

    @LocalServerPort
    private int serverPort;

    private final HttpClient http = HttpClient.newHttpClient();

    @AfterAll
    void closeClient() {
        http.close();
    }

    @Test
    void request_withCorrelationIdHeader_logsJsonWithThatIdAndEchoesIt(CapturedOutput output) throws Exception {
        HttpResponse<String> response = get("/api/v1/does-not-exist", "it-correlation-1");

        assertThat(response.headers().firstValue("X-Correlation-Id")).hasValue("it-correlation-1");
        // The request is logged after the response was sent, so the line can appear a moment later.
        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(
                                output.getOut().lines().filter(line -> line.contains("/api/v1/does-not-exist")))
                        .isNotEmpty()
                        .allSatisfy(line -> assertThat(line)
                                .startsWith("{")
                                .endsWith("}")
                                .contains("\"correlationId\":\"it-correlation-1\"")));
    }

    @Test
    void request_withoutCorrelationIdHeader_generatesOne() throws Exception {
        HttpResponse<String> response = get("/api/v1/does-not-exist", null);

        assertThat(response.headers().firstValue("X-Correlation-Id"))
                .hasValueSatisfying(id -> assertThat(id).matches("[0-9a-f-]{36}"));
    }

    private HttpResponse<String> get(String path, @Nullable String correlationId) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + serverPort + path));
        if (correlationId != null) {
            request.header("X-Correlation-Id", correlationId);
        }
        return http.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
