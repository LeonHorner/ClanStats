package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.clangames.internal.ClanGamesRules.Observation;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DailyPointsTest {

    private static final Instant START = Instant.parse("2027-01-22T08:00:00Z");
    private static final Event EVENT = new Event(1, START, START.plus(Duration.ofDays(6)), 4_000);
    private static final long BASELINE = 100_000;

    private static Observation at(long hours, long gained) {
        return new Observation(BASELINE + gained, START.plus(Duration.ofHours(hours)));
    }

    @Test
    void withoutObservations_everyDayHasNoPoints() {
        assertThat(DailyPoints.of(EVENT, BASELINE, List.of())).containsExactly(0, 0, 0, 0, 0, 0);
    }

    @Test
    void gains_areCreditedToTheDayTheyWereObserved() {
        var observations = List.of(at(2, 300), at(20, 500), at(30, 1_200));

        assertThat(DailyPoints.of(EVENT, BASELINE, observations)).containsExactly(500, 700, 0, 0, 0, 0);
    }

    @Test
    void aDayWithoutGains_hasNoPoints() {
        var observations = List.of(at(5, 1_000), at(60, 1_500));

        assertThat(DailyPoints.of(EVENT, BASELINE, observations)).containsExactly(1_000, 0, 500, 0, 0, 0);
    }

    @Test
    void anObservationAtTheStartOfADay_belongsToThatDay() {
        var observations = List.of(at(23, 100), at(24, 300));

        assertThat(DailyPoints.of(EVENT, BASELINE, observations)).containsExactly(100, 200, 0, 0, 0, 0);
    }

    @Test
    void gainsAboveTheCap_areNotCredited() {
        var observations = List.of(at(10, 3_000), at(30, 5_000), at(60, 9_000));

        assertThat(DailyPoints.of(EVENT, BASELINE, observations)).containsExactly(3_000, 1_000, 0, 0, 0, 0);
    }

    @Test
    void observationsAfterTheEnd_countForTheLastDay() {
        var observations = List.of(at(10, 1_000), at(6 * 24 + 5, 1_800));

        assertThat(DailyPoints.of(EVENT, BASELINE, observations)).containsExactly(1_000, 0, 0, 0, 0, 800);
    }

    @Test
    void valuesBelowTheBaseline_countAsNoPoints() {
        var observations = List.of(at(2, -500), at(26, 400));

        assertThat(DailyPoints.of(EVENT, BASELINE, observations)).containsExactly(0, 400, 0, 0, 0, 0);
    }

    @Test
    void observationOrder_doesNotMatter() {
        var observations = List.of(at(30, 1_200), at(2, 300), at(20, 500));

        assertThat(DailyPoints.of(EVENT, BASELINE, observations)).containsExactly(500, 700, 0, 0, 0, 0);
    }

    @Test
    void aPartialLastDay_isADayOfItsOwn() {
        var event = new Event(1, START, START.plus(Duration.ofHours(30)), 4_000);

        assertThat(DailyPoints.of(event, BASELINE, List.of(at(29, 100)))).containsExactly(0, 100);
    }
}
