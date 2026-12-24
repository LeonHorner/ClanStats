package app.clanstats.wars.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class WarWinnerTest {

    @ParameterizedTest
    @CsvSource({
        "3, 2, 50.0, 90.0, CLAN_1",
        "2, 3, 90.0, 50.0, CLAN_2",
        "3, 3, 60.1, 60.0, CLAN_1",
        "3, 3, 60.0, 60.1, CLAN_2",
        "3, 3, 60.0, 60.0, TIE",
        "0, 0, 0, 0, TIE"
    })
    void of_comparesStarsThenDestruction(
            int clan1Stars,
            int clan2Stars,
            BigDecimal clan1Destruction,
            BigDecimal clan2Destruction,
            WarWinner winner) {
        assertThat(WarWinner.of(clan1Stars, clan2Stars, clan1Destruction, clan2Destruction))
                .isEqualTo(winner);
    }

    @ParameterizedTest
    @CsvSource({
        "CLAN_1, true, win",
        "CLAN_1, false, lose",
        "CLAN_2, true, lose",
        "CLAN_2, false, win",
        "TIE, true, tie",
        "TIE, false, tie"
    })
    void resultFor_isFromThePerspectiveOfTheClan(WarWinner winner, boolean first, String result) {
        assertThat(winner.resultFor(first)).isEqualTo(result);
    }

    @Test
    void storedValues_matchTheDatabaseConstraint() {
        assertThat(WarWinner.values()).extracting(WarWinner::value).containsExactly("clan_1", "clan_2", "tie");
    }

    @ParameterizedTest
    @EnumSource(WarWinner.class)
    void fromValue_readsTheStoredValue(WarWinner winner) {
        assertThat(WarWinner.fromValue(winner.value())).isEqualTo(winner);
    }
}
