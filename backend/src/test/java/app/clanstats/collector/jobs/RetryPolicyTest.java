package app.clanstats.collector.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.clanstats.collector.cocapi.ApiResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class RetryPolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");

    private final RetryPolicy policy = new RetryPolicy(TestProperties.defaults());

    static Stream<ApiResponse> transientFailures() {
        return Stream.of(
                new ApiResponse.Timeout(), new ApiResponse.NetworkError("reset"), new ApiResponse.ServerError(500));
    }

    @ParameterizedTest
    @CsvSource({"1, 1", "2, 2", "3, 4", "6, 32", "7, 60", "30, 60", "1000, 60"})
    void transientFailure_backsOffExponentiallyUpToTheMaximum(int attempts, long minutes) {
        transientFailures()
                .forEach(failure -> assertThat(policy.nextAttempt(failure, attempts, NOW))
                        .as("%s after %d attempts", failure, attempts)
                        .isEqualTo(NOW.plus(Duration.ofMinutes(minutes))));
    }

    @Test
    void throttled_retriesAfterThePause() {
        assertThat(policy.nextAttempt(new ApiResponse.Throttled(Duration.ofSeconds(5)), 1, NOW))
                .isEqualTo(NOW.plusSeconds(5));
    }

    @ParameterizedTest
    @MethodSource("operationalFailures")
    void operationalFailure_retriesAfterTheMaintenanceDelay(ApiResponse failure) {
        assertThat(policy.nextAttempt(failure, 3, NOW)).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
    }

    static Stream<ApiResponse> operationalFailures() {
        return Stream.of(new ApiResponse.Maintenance(), new ApiResponse.InvalidKey(1));
    }

    @ParameterizedTest
    @MethodSource("unavailableResources")
    void unavailableResource_retriesAfterTheUnavailableDelay(ApiResponse failure) {
        assertThat(policy.nextAttempt(failure, 1, NOW)).isEqualTo(NOW.plus(Duration.ofHours(6)));
    }

    static Stream<Arguments> unavailableResources() {
        return Stream.of(
                Arguments.of(new ApiResponse.NotFound(NOW)),
                Arguments.of(new ApiResponse.AccessDenied(NOW, "accessDenied")),
                Arguments.of(new ApiResponse.BadRequest(400, "badRequest")));
    }

    @Test
    void success_isNotAFailure() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> policy.nextAttempt(new ApiResponse.Success(200, "{}", NOW, null), 1, NOW));
    }
}
