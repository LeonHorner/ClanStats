package app.clanstats.schema;

import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_OBSERVATIONS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_RESULTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_TARGETS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_TARGET_TOWN_HALLS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClanGamesSchemaIT extends SchemaTest {

    @Test
    void event_endingWhenItStarts_isRejected() {
        assertRejectedBy("ck_clan_games_events_ends_after_starts", () -> clanGamesEvent(T0, T0));
    }

    @Test
    void event_endingOneSecondAfterItStarts_isAccepted() {
        assertAccepted(() -> clanGamesEvent(T0, T0.plusSeconds(1)));
    }

    @Test
    void event_withZeroPointsCap_isRejected() {
        assertRejectedBy("ck_clan_games_events_points_cap", () -> eventWithCap(0));
    }

    @Test
    void event_withPointsCapOfOne_isAccepted() {
        assertAccepted(() -> eventWithCap(1));
    }

    @Test
    void event_overlappingAnotherEvent_isRejected() {
        clanGamesEvent(T0, T0.plusDays(6));

        assertRejectedBy("ex_clan_games_events_no_overlap", () -> clanGamesEvent(T0.plusDays(5), T0.plusDays(12)));
    }

    @Test
    void event_startingWhenAnotherEnds_isAccepted() {
        clanGamesEvent(T0, T0.plusDays(6));

        assertAccepted(() -> clanGamesEvent(T0.plusDays(6), T0.plusDays(12)));
    }

    @Test
    void result_forTheSamePlayerAndEventTwice_isRejected() {
        var refs = new Refs(clanGamesEvent(T0, T0.plusDays(6)), player("#2PQ0LY"), clan("#8YJ2Q"));
        result(refs, 100, 200, 100, T0.plusDays(1));

        assertRejectedBy("uq_clan_games_results_event_player", () -> result(refs, 100, 300, 200, T0.plusDays(2)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void result_withNonNegativePoints_isAccepted(int points) {
        var refs = new Refs(clanGamesEvent(T0, T0.plusDays(6)), player("#2PQ0LY"), clan("#8YJ2Q"));

        assertAccepted(() -> result(refs, 100, 100 + points, points, T0.plusDays(1)));
    }

    @Test
    void result_withNegativePoints_isRejected() {
        var refs = new Refs(clanGamesEvent(T0, T0.plusDays(6)), player("#2PQ0LY"), clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_games_results_points", () -> result(refs, 100, 100, -1, T0.plusDays(1)));
    }

    @Test
    void result_withLatestValueBelowBaseline_isRejected() {
        var refs = new Refs(clanGamesEvent(T0, T0.plusDays(6)), player("#2PQ0LY"), clan("#8YJ2Q"));

        assertRejectedBy(
                "ck_clan_games_results_latest_not_below_baseline", () -> result(refs, 100, 99, 0, T0.plusDays(1)));
    }

    @Test
    void result_observedLatestBeforeBaseline_isRejected() {
        var refs = new Refs(clanGamesEvent(T0, T0.plusDays(6)), player("#2PQ0LY"), clan("#8YJ2Q"));

        assertRejectedBy(
                "ck_clan_games_results_latest_after_baseline", () -> result(refs, 100, 100, 0, T0.minusSeconds(1)));
    }

    @Test
    void target_withZeroPoints_isRejected() {
        assertRejectedBy("ck_clan_games_targets_points", () -> target(null, 0));
    }

    @Test
    void target_withOnePoint_isAccepted() {
        assertAccepted(() -> target(null, 1));
    }

    @Test
    void defaultTarget_twiceWithTheSameValidFrom_isRejected() {
        target(null, 1_000);

        assertRejectedBy("uq_clan_games_targets_clan_valid_from", () -> target(null, 2_000));
    }

    @Test
    void clanTarget_withTheValidFromOfTheDefault_isAccepted() {
        target(null, 1_000);

        assertAccepted(() -> target("#2PQ0LY", 2_000));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void townHallEntry_belowLevelOne_isRejected(int level) {
        long target = target(null, 1_000);

        assertRejectedBy("ck_clan_games_target_town_halls_from_level", () -> townHall(target, level, 2_000));
    }

    @Test
    void townHallEntry_fromLevelOne_isAccepted() {
        long target = target(null, 1_000);

        assertAccepted(() -> townHall(target, 1, 2_000));
    }

    @Test
    void townHallEntry_withZeroPoints_isRejected() {
        long target = target(null, 1_000);

        assertRejectedBy("ck_clan_games_target_town_halls_points", () -> townHall(target, 12, 0));
    }

    @Test
    void result_withTownHallLevelZero_isRejected() {
        var refs = new Refs(clanGamesEvent(T0, T0.plusDays(6)), player("#2PQ0LY"), clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_games_results_baseline_town_hall_level", () -> resultWithTownHall(refs, 0));
    }

    @Test
    void result_withTownHallLevelOneOrUnknown_isAccepted() {
        var refs = new Refs(clanGamesEvent(T0, T0.plusDays(6)), player("#2PQ0LY"), clan("#8YJ2Q"));
        var other = new Refs(refs.event(), player("#8YJ2Q"), refs.clan());

        assertAccepted(() -> resultWithTownHall(refs, 1));
        assertAccepted(() -> resultWithTownHall(other, null));
    }

    @Test
    void observation_withNegativeValue_isRejected() {
        long event = clanGamesEvent(T0, T0.plusDays(6));
        long player = player("#2PQ0LY");

        assertRejectedBy("ck_clan_games_observations_value", () -> observation(event, player, -1));
    }

    @Test
    void observation_withValueZero_isAccepted() {
        long event = clanGamesEvent(T0, T0.plusDays(6));
        long player = player("#2PQ0LY");

        assertAccepted(() -> observation(event, player, 0));
    }

    @Test
    void deletingAPlayer_deletesTheirResultsAndObservations() {
        var refs = new Refs(clanGamesEvent(T0, T0.plusDays(6)), player("#2PQ0LY"), clan("#8YJ2Q"));
        result(refs, 100, 200, 100, T0.plusDays(1));
        observation(refs.event(), refs.player(), 200);

        dsl.deleteFrom(PLAYERS).where(PLAYERS.ID.eq(refs.player())).execute();

        assertThat(dsl.fetchCount(CLAN_GAMES_RESULTS)).isZero();
        assertThat(dsl.fetchCount(CLAN_GAMES_OBSERVATIONS)).isZero();
    }

    private void observation(long event, long player, long value) {
        dsl.insertInto(CLAN_GAMES_OBSERVATIONS)
                .set(CLAN_GAMES_OBSERVATIONS.EVENT_ID, event)
                .set(CLAN_GAMES_OBSERVATIONS.PLAYER_ID, player)
                .set(CLAN_GAMES_OBSERVATIONS.OBSERVED_AT, T0)
                .set(CLAN_GAMES_OBSERVATIONS.VALUE, value)
                .execute();
    }

    private record Refs(long event, long player, long clan) {}

    private long target(@Nullable String clanTag, int points) {
        return dsl.insertInto(CLAN_GAMES_TARGETS)
                .set(CLAN_GAMES_TARGETS.CLAN_TAG, clanTag)
                .set(CLAN_GAMES_TARGETS.VALID_FROM, T0)
                .set(CLAN_GAMES_TARGETS.POINTS, points)
                .returning(CLAN_GAMES_TARGETS.ID)
                .fetchSingle()
                .getId();
    }

    private void townHall(long target, int fromLevel, int points) {
        dsl.insertInto(CLAN_GAMES_TARGET_TOWN_HALLS)
                .set(CLAN_GAMES_TARGET_TOWN_HALLS.TARGET_ID, target)
                .set(CLAN_GAMES_TARGET_TOWN_HALLS.FROM_LEVEL, fromLevel)
                .set(CLAN_GAMES_TARGET_TOWN_HALLS.POINTS, points)
                .execute();
    }

    private void resultWithTownHall(Refs refs, @Nullable Integer townHallLevel) {
        result(refs, 100, 100, 0, T0);
        dsl.update(CLAN_GAMES_RESULTS)
                .set(CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL, townHallLevel)
                .where(CLAN_GAMES_RESULTS.PLAYER_ID.eq(refs.player()))
                .execute();
    }

    private void eventWithCap(int cap) {
        dsl.insertInto(CLAN_GAMES_EVENTS)
                .set(CLAN_GAMES_EVENTS.STARTS_AT, T0)
                .set(CLAN_GAMES_EVENTS.ENDS_AT, T0.plusDays(6))
                .set(CLAN_GAMES_EVENTS.POINTS_CAP, cap)
                .execute();
    }

    /** Inserts a result whose baseline was observed at {@link #T0}. */
    private void result(Refs refs, long baseline, long latest, int points, OffsetDateTime latestObservedAt) {
        dsl.insertInto(CLAN_GAMES_RESULTS)
                .set(CLAN_GAMES_RESULTS.EVENT_ID, refs.event())
                .set(CLAN_GAMES_RESULTS.PLAYER_ID, refs.player())
                .set(CLAN_GAMES_RESULTS.CLAN_ID, refs.clan())
                .set(CLAN_GAMES_RESULTS.BASELINE_VALUE, baseline)
                .set(CLAN_GAMES_RESULTS.BASELINE_OBSERVED_AT, T0)
                .set(CLAN_GAMES_RESULTS.LATEST_VALUE, latest)
                .set(CLAN_GAMES_RESULTS.LATEST_OBSERVED_AT, latestObservedAt)
                .set(CLAN_GAMES_RESULTS.POINTS, points)
                .execute();
    }
}
