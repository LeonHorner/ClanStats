package app.clanstats;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Runs requests through MockMvc, which executes the filter chain in the test thread: when a request
 * returns, its log line has been written, so the test does not depend on timing.
 */
@SpringBootTest(properties = "management.server.port=0")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class StructuredLoggingIT {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void request_withCorrelationIdHeader_logsJsonWithThatIdAndEchoesIt(CapturedOutput output) {
        assertThat(mvc.get().uri("/api/v1/does-not-exist").header("X-Correlation-Id", "it-correlation-1"))
                .hasHeader("X-Correlation-Id", "it-correlation-1");

        assertThat(output.getOut().lines().filter(line -> line.contains("/api/v1/does-not-exist")))
                .isNotEmpty()
                .allSatisfy(line -> assertThat(line)
                        .startsWith("{")
                        .endsWith("}")
                        .contains("\"correlationId\":\"it-correlation-1\""));
    }

    @Test
    void request_withoutCorrelationIdHeader_generatesOne() {
        assertThat(mvc.get().uri("/api/v1/does-not-exist"))
                .headers()
                .hasHeaderSatisfying(
                        "X-Correlation-Id",
                        values -> assertThat(values)
                                .singleElement()
                                .satisfies(id -> assertThat(id).matches("[0-9a-f-]{36}")));
    }
}
