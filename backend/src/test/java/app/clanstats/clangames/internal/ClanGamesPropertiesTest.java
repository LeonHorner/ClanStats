package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.clanstats.clangames.internal.ClanGamesProperties.ScheduleProperties;
import app.clanstats.clangames.internal.ClanGamesProperties.TargetProperties;
import app.clanstats.clangames.internal.ClanGamesProperties.TownHallProperties;
import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.clangames.internal.ClanGamesTargets.TownHallPoints;
import app.clanstats.coc.Tag;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClanGamesPropertiesTest {

    private static final Instant VALID_FROM = Instant.parse("2027-01-22T08:00:00Z");

    @Test
    void target_withAClanAsUsersTypeIt_becomesATargetOfThatClan() {
        var properties =
                new TargetProperties("2pq0ly", VALID_FROM, 1_000, null, List.of(new TownHallProperties(12, 2_000)));

        assertThat(properties.toTarget())
                .isEqualTo(new Target(new Tag("#2PQ0LY"), VALID_FROM, 1_000, List.of(new TownHallPoints(12, 2_000))));
    }

    @Test
    @SuppressWarnings("NullAway") // Configuration binding passes null for a missing list.
    void target_withoutClanOrTownHalls_isADefaultWithBasePointsOnly() {
        assertThat(new TargetProperties(null, VALID_FROM, 1, null, null).toTarget())
                .isEqualTo(new Target(null, VALID_FROM, 1, List.of()));
    }

    @Test
    void target_withoutPoints_isRejected() {
        assertThatThrownBy(() -> new TargetProperties(null, VALID_FROM, 0, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void target_listingATownHallLevelTwice_isRejected() {
        var entries = List.of(new TownHallProperties(12, 2_000), new TownHallProperties(12, 3_000));

        assertThatThrownBy(() -> new TargetProperties(null, VALID_FROM, 1_000, null, entries))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void townHallEntry_fromLevelOneWithOnePoint_isAccepted() {
        assertThat(new TownHallProperties(1, 1).points()).isEqualTo(1);
    }

    @Test
    void townHallEntry_belowLevelOne_isRejected() {
        assertThatThrownBy(() -> new TownHallProperties(0, 1_000)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void townHallEntry_withoutPoints_isRejected() {
        assertThatThrownBy(() -> new TownHallProperties(12, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("NullAway") // Configuration binding passes null for missing lists.
    void missingEventsAndTargets_areEmpty() {
        var properties = new ClanGamesProperties(Duration.ofDays(1), Duration.ofDays(2), schedule(22, 28), null, null);

        assertThat(properties.events()).isEmpty();
        assertThat(properties.targets()).isEmpty();
    }

    private static ScheduleProperties schedule(int startDay, int endDay) {
        return new ScheduleProperties(true, startDay, endDay, LocalTime.of(8, 0), 10_000);
    }

    @Test
    void target_withPointsPerTownHallLevel_growsWithTheLevel() {
        var target = new TargetProperties(null, VALID_FROM, 1_500, 100, List.of()).toTarget();

        assertThat(target.pointsFor(1)).isEqualTo(100);
        assertThat(target.pointsFor(14)).isEqualTo(1_400);
        assertThat(target.pointsFor(ClanGamesProperties.MAX_TOWN_HALL_LEVEL)).isEqualTo(3_000);
        assertThat(target.pointsFor(null)).isEqualTo(1_500);
    }

    @Test
    void target_withoutAPointPerTownHallLevel_isRejected() {
        assertThatThrownBy(() -> new TargetProperties(null, VALID_FROM, 1_500, 0, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void target_withPointsPerLevelAndAListOfLevels_isRejected() {
        var entries = List.of(new TownHallProperties(12, 2_000));

        assertThatThrownBy(() -> new TargetProperties(null, VALID_FROM, 1_500, 100, entries))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({"1, 2", "27, 28", "1, 28"})
    void schedule_withinEveryMonth_isAccepted(int startDay, int endDay) {
        assertThat(schedule(startDay, endDay).toSchedule())
                .isEqualTo(new ClanGamesSchedule(startDay, endDay, LocalTime.of(8, 0), 10_000));
    }

    @ParameterizedTest
    @CsvSource({"0, 6", "22, 29", "22, 22", "23, 22"})
    void schedule_thatDoesNotFitEveryMonth_isRejected(int startDay, int endDay) {
        assertThatThrownBy(() -> schedule(startDay, endDay)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void schedule_withoutPoints_isRejected() {
        assertThat(new ScheduleProperties(true, 22, 28, LocalTime.of(8, 0), 1).pointsCap())
                .isEqualTo(1);
        assertThatThrownBy(() -> new ScheduleProperties(true, 22, 28, LocalTime.of(8, 0), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
