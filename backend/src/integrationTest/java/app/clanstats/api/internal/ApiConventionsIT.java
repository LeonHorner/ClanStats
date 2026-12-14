package app.clanstats.api.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.TestcontainersConfiguration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(properties = "management.server.port=0")
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ApiConventionsIT.ConventionsTestController.class})
class ApiConventionsIT {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void unknownPath_isANotFoundProblem() {
        assertThat(mvc.get().uri("/api/v1/does-not-exist"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo(404);
    }

    @Test
    void missingResource_isANotFoundProblemWithDetail() {
        assertThat(mvc.get().uri("/api/v1/test/clans/{tag}", "#2PQ0LY"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("Clan #2PQ0LY is not tracked");
    }

    @Test
    void invalidTag_isABadRequestProblem() {
        assertThat(mvc.get().uri("/api/v1/test/clans/not-a-tag"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("'not-a-tag' is not a valid player or clan tag");
    }

    @Test
    void limitOutOfBounds_isABadRequestProblem() {
        assertThat(mvc.get().uri("/api/v1/test/items?limit=101"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("limit must be between 1 and 100");
    }

    @Test
    void malformedParameter_isABadRequestProblem() {
        assertThat(mvc.get().uri("/api/v1/test/items?limit=many"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void unexpectedFailure_isAnInternalErrorProblemWithoutInternals() {
        var result = mvc.get().uri("/api/v1/test/failure").header("X-Correlation-Id", "failure-1");

        assertThat(result)
                .hasStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyText()
                .doesNotContain("password")
                .doesNotContain("IllegalStateException")
                .contains("\"correlationId\":\"failure-1\"");
    }

    @Test
    void pages_containItemsWithIsoTimestampsAndTheNextCursor() {
        assertThat(mvc.get().uri("/api/v1/test/items")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                        {"items":[{"tag":"#2PQ0LY","observedAt":"2026-12-13T12:00:00.500Z"}],"nextCursor":"bmV4dA"}
                        """);
    }

    @Test
    void readResponses_carryAnEtagAndAnswerConditionalRequests() {
        var first = mvc.get().uri("/api/v1/test/items").exchange();
        String etag = Objects.requireNonNull(first.getResponse().getHeader("ETag"), "ETag header");

        assertThat(etag).isNotBlank();
        assertThat(mvc.get().uri("/api/v1/test/items").header("If-None-Match", etag))
                .hasStatus(HttpStatus.NOT_MODIFIED);
    }

    /** Endpoints that exercise the API conventions; nested in the test, so component scanning ignores it. */
    @RestController
    static class ConventionsTestController {

        record Item(String tag, Instant observedAt) {}

        @GetMapping("/api/v1/test/items")
        Page<Item> items(@RequestParam(required = false) @Nullable Integer limit) {
            int pageSize = Paging.limit(limit);
            return new Page<>(
                    List.of(new Item("#2PQ0LY", Instant.parse("2026-12-13T12:00:00.5Z")))
                            .subList(0, Math.min(1, pageSize)),
                    Paging.cursor("next"));
        }

        @GetMapping("/api/v1/test/clans/{tag}")
        Item clan(@PathVariable String tag) {
            throw new NotFoundException("Clan " + ApiParameters.tag(tag) + " is not tracked");
        }

        @GetMapping("/api/v1/test/failure")
        Item failure() {
            throw new IllegalStateException("database password is wrong");
        }
    }
}
