package app.clanstats.collector.cocapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CacheControlTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "max-age=600 | 600",
                "public, max-age=30 | 30",
                "max-age=0 | 0",
                "MAX-AGE=10 | 10",
                "max-age=5, must-revalidate | 5",
                "no-transform,max-age=120 | 120"
            })
    void maxAge_withValidDirective_returnsIt(String header, long seconds) {
        assertThat(CacheControl.maxAge(header)).contains(Duration.ofSeconds(seconds));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"no-cache", "max-age=", "max-age=abc", "max-age=-5", "s-maxage=60", "max-age = 10"})
    void maxAge_withoutValidDirective_isEmpty(@Nullable String header) {
        assertThat(CacheControl.maxAge(header)).isEmpty();
    }
}
