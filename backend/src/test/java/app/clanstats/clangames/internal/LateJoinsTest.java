package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.clangames.ClanGamesQueries.LateJoinView;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LateJoinsTest {

    private static final Instant START = Instant.parse("2026-12-22T08:00:00Z");
    private static final Instant END = Instant.parse("2026-12-28T08:00:00Z");

    private static Instant hours(long hours) {
        return START.plus(Duration.ofHours(hours));
    }

    @Test
    void joinDuringTheEvent_hasItsDayAndTheTimeLeft() {
        assertThat(LateJoins.of(START, END, false, hours(100)))
                .isEqualTo(new LateJoinView(hours(100), 5, Duration.ofHours(44)));
    }

    @ParameterizedTest
    @CsvSource({"1, 1", "23, 1", "24, 2", "143, 6", "144, 6"})
    void day_countsFromTheStartIn24HourSteps(long hoursAfterStart, int day) {
        assertThat(LateJoins.of(START, END, false, hours(hoursAfterStart)))
                .extracting(LateJoinView::day)
                .isEqualTo(day);
    }

    @Test
    void joinAtTheEnd_hasNoTimeLeft() {
        assertThat(LateJoins.of(START, END, false, END)).isEqualTo(new LateJoinView(END, 6, Duration.ZERO));
    }

    @Test
    void memberAtTheStart_didNotJoinLate() {
        assertThat(LateJoins.of(START, END, true, hours(100))).isNull();
    }

    @Test
    void withoutAJoin_isNotLate() {
        assertThat(LateJoins.of(START, END, false, null)).isNull();
    }

    @Test
    void joinAtTheStartOrAfterTheEnd_isNotLate() {
        assertThat(LateJoins.of(START, END, false, START)).isNull();
        assertThat(LateJoins.of(START, END, false, END.plusSeconds(1))).isNull();
    }

    @Test
    void eventShorterThanADay_hasOneDay() {
        Instant shortEnd = START.plus(Duration.ofHours(10));

        assertThat(LateJoins.of(START, shortEnd, false, START.plus(Duration.ofHours(9))))
                .isEqualTo(new LateJoinView(START.plus(Duration.ofHours(9)), 1, Duration.ofHours(1)));
    }
}
