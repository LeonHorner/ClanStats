package app.clanstats.coc;

import static org.assertj.core.api.Assertions.assertThat;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class WarStateTest {

    @ParameterizedTest
    @CsvSource({
        "notInWar, NOT_IN_WAR",
        "NOT_IN_WAR, NOT_IN_WAR",
        "preparation, PREPARATION",
        "PREPARATION, PREPARATION",
        "inWar, IN_WAR",
        "IN_WAR, IN_WAR",
        "WAR, IN_WAR",
        "warEnded, ENDED",
        "ENDED, ENDED"
    })
    void parse_acceptsObservedAndDocumentedSpellings(String value, WarState expected) {
        assertThat(WarState.parse(value)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"IN_MATCHMAKING", "ENTER_WAR", "MATCHED", "CLAN_NOT_FOUND", "ACCESS_DENIED", "unknown"})
    void parse_withOtherValues_isUnknown(@Nullable String value) {
        assertThat(WarState.parse(value)).isEqualTo(WarState.UNKNOWN);
    }
}
