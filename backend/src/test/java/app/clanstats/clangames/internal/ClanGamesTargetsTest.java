package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.clangames.ClanGamesQueries.TargetStatus;
import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.clangames.internal.ClanGamesTargets.TownHallPoints;
import app.clanstats.coc.Tag;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClanGamesTargetsTest {

    private static final Tag CLAN = new Tag("#2PQ0LY");
    private static final Tag OTHER_CLAN = new Tag("#8YJ2Q");
    private static final Instant JANUARY = Instant.parse("2027-01-22T08:00:00Z");
    private static final Instant FEBRUARY = Instant.parse("2027-02-22T08:00:00Z");
    private static final Instant MARCH = Instant.parse("2027-03-22T08:00:00Z");

    private static Target defaultTarget(Instant validFrom, int points, TownHallPoints... townHalls) {
        return new Target(null, validFrom, points, List.of(townHalls));
    }

    private static Target clanTarget(Tag clan, Instant validFrom, int points) {
        return new Target(clan, validFrom, points, List.of());
    }

    private static Event event(Instant start, int pointsCap) {
        return new Event(1, start, start.plus(Duration.ofDays(6)), pointsCap);
    }

    @Test
    void applicable_withoutTargets_isEmpty() {
        assertThat(new ClanGamesTargets(List.of()).applicable(CLAN, JANUARY)).isEmpty();
    }

    @Test
    void applicable_defaultTarget_appliesFromItsFirstEvent() {
        var target = defaultTarget(JANUARY, 1_000);
        var targets = new ClanGamesTargets(List.of(target));

        assertThat(targets.applicable(CLAN, JANUARY)).contains(target);
        assertThat(targets.applicable(CLAN, FEBRUARY)).contains(target);
    }

    @Test
    void applicable_toAnEventBeforeTheTarget_isEmpty() {
        var targets = new ClanGamesTargets(List.of(defaultTarget(JANUARY, 1_000)));

        assertThat(targets.applicable(CLAN, JANUARY.minusSeconds(1))).isEmpty();
    }

    @Test
    void applicable_laterTarget_replacesTheEarlierOneOnlyForLaterEvents() {
        var january = defaultTarget(JANUARY, 1_000);
        var march = defaultTarget(MARCH, 2_000);
        var targets = new ClanGamesTargets(List.of(march, january));

        assertThat(targets.applicable(CLAN, FEBRUARY)).contains(january);
        assertThat(targets.applicable(CLAN, MARCH)).contains(march);
    }

    @Test
    void applicable_clanTarget_takesPrecedenceOverANewerDefault() {
        var clan = clanTarget(CLAN, JANUARY, 3_000);
        var targets = new ClanGamesTargets(List.of(clan, defaultTarget(FEBRUARY, 1_000)));

        assertThat(targets.applicable(CLAN, MARCH)).contains(clan);
    }

    @Test
    void applicable_clanTargetOfAnotherClan_doesNotApply() {
        var fallback = defaultTarget(JANUARY, 1_000);
        var targets = new ClanGamesTargets(List.of(clanTarget(OTHER_CLAN, JANUARY, 3_000), fallback));

        assertThat(targets.applicable(CLAN, FEBRUARY)).contains(fallback);
    }

    @Test
    void applicable_clanTargetNotYetValid_fallsBackToTheDefault() {
        var fallback = defaultTarget(JANUARY, 1_000);
        var targets = new ClanGamesTargets(List.of(clanTarget(CLAN, MARCH, 3_000), fallback));

        assertThat(targets.applicable(CLAN, FEBRUARY)).contains(fallback);
    }

    @Test
    void pointsFor_usesTheEntryOfTheHighestReachedTownHallLevel() {
        var target = defaultTarget(JANUARY, 1_000, new TownHallPoints(15, 4_000), new TownHallPoints(12, 2_000));

        assertThat(target.pointsFor(11)).isEqualTo(1_000);
        assertThat(target.pointsFor(12)).isEqualTo(2_000);
        assertThat(target.pointsFor(14)).isEqualTo(2_000);
        assertThat(target.pointsFor(15)).isEqualTo(4_000);
        assertThat(target.pointsFor(17)).isEqualTo(4_000);
    }

    @Test
    void pointsFor_unknownTownHallLevel_usesTheBasePoints() {
        var target = defaultTarget(JANUARY, 1_000, new TownHallPoints(12, 2_000));

        assertThat(target.pointsFor(null)).isEqualTo(1_000);
    }

    @Test
    void status_atTheTarget_isReached() {
        assertThat(ClanGamesTargets.status(1_000, 1_000, false, false)).isEqualTo(TargetStatus.REACHED);
    }

    @Test
    void status_reachedAfterJoiningLate_isStillReached() {
        assertThat(ClanGamesTargets.status(1_200, 1_000, true, true)).isEqualTo(TargetStatus.REACHED);
    }

    @Test
    void status_belowTheTargetAfterJoiningLate_isJoinedLate() {
        assertThat(ClanGamesTargets.status(999, 1_000, true, true)).isEqualTo(TargetStatus.JOINED_LATE);
    }

    @Test
    void status_belowTheTargetWhileTheEventRuns_isInProgress() {
        assertThat(ClanGamesTargets.status(999, 1_000, false, false)).isEqualTo(TargetStatus.IN_PROGRESS);
    }

    @Test
    void status_belowTheTargetAfterTheEvent_isMissed() {
        assertThat(ClanGamesTargets.status(999, 1_000, false, true)).isEqualTo(TargetStatus.MISSED);
    }

    @Test
    void violations_targetUpToTheCap_isValid() {
        var targets = new ClanGamesTargets(List.of(defaultTarget(JANUARY, 4_000, new TownHallPoints(12, 4_000))));

        assertThat(targets.violations(List.of(event(JANUARY, 4_000)))).isEmpty();
    }

    @Test
    void violations_basePointsAboveTheCap_areReported() {
        var targets = new ClanGamesTargets(List.of(defaultTarget(JANUARY, 4_001)));

        assertThat(targets.violations(List.of(event(JANUARY, 4_000)))).hasSize(1);
    }

    @Test
    void violations_townHallPointsAboveTheCap_areReported() {
        var targets = new ClanGamesTargets(List.of(defaultTarget(JANUARY, 1_000, new TownHallPoints(15, 5_000))));

        assertThat(targets.violations(List.of(event(JANUARY, 4_000)))).hasSize(1);
    }

    @Test
    void violations_clanTargetAboveTheCap_areReported() {
        var targets = new ClanGamesTargets(List.of(clanTarget(CLAN, JANUARY, 5_000), defaultTarget(JANUARY, 1_000)));

        assertThat(targets.violations(List.of(event(FEBRUARY, 4_000)))).hasSize(1);
    }

    @Test
    void violations_targetAboveTheCapOfAnEarlierEvent_isValid() {
        var targets = new ClanGamesTargets(List.of(defaultTarget(FEBRUARY, 5_000)));

        assertThat(targets.violations(List.of(event(JANUARY, 4_000)))).isEmpty();
    }

    @Test
    void violations_nameTheTargetTheClanAndTheEvent() {
        var targets = new ClanGamesTargets(List.of(clanTarget(CLAN, JANUARY, 5_000)));

        assertThat(targets.violations(List.of(event(FEBRUARY, 4_000))))
                .containsExactly("The Clan Games target valid from 2027-01-22T08:00:00Z for clan #2PQ0LY requires 5000"
                        + " points, above the cap of 4000 of the event starting 2027-02-22T08:00:00Z");
    }

    @Test
    void violations_ofTheDefault_areReportedOnceEvenIfClansFallBackToIt() {
        var targets = new ClanGamesTargets(List.of(defaultTarget(JANUARY, 5_000), clanTarget(CLAN, MARCH, 1_000)));

        assertThat(targets.violations(List.of(event(FEBRUARY, 4_000))))
                .containsExactly("The Clan Games target valid from 2027-01-22T08:00:00Z requires 5000 points, above"
                        + " the cap of 4000 of the event starting 2027-02-22T08:00:00Z");
    }
}
