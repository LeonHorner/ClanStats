package app.clanstats.coc;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CocTimestampsTest {

    @ParameterizedTest
    @CsvSource({
        "20261213T180000.000Z, 2026-12-13T18:00:00Z",
        "20261213T180000.123Z, 2026-12-13T18:00:00.123Z",
        "20261231T235959.999Z, 2026-12-31T23:59:59.999Z",
        "20270101T000000.000Z, 2027-01-01T00:00:00Z"
    })
    void parse_withApiFormat_returnsTheInstant(String value, Instant expected) {
        assertThat(CocTimestamps.parse(value)).contains(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(
            strings = {"2026-12-13T18:00:00Z", "20261313T180000.000Z", "20261213T180000Z", "20261213T180000.000", "x"})
    void parse_withOtherInput_isEmpty(@Nullable String value) {
        assertThat(CocTimestamps.parse(value)).isEmpty();
    }
}
