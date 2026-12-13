package app.clanstats.schema;

import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_RESULTS;

import java.time.OffsetDateTime;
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

    private record Refs(long event, long player, long clan) {}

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
