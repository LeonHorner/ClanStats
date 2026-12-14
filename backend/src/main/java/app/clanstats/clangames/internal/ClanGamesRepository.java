package app.clanstats.clangames.internal;

import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_RESULTS;

import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.clangames.internal.ClanGamesRules.Observation;
import app.clanstats.clangames.internal.ClanGamesRules.Result;
import app.clanstats.jooq.tables.records.ClanGamesEventsRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** Stores Clan Games events and results. */
@Component
class ClanGamesRepository {

    /** A stored result with the clan the player belonged to at the latest observation. */
    record StoredResult(Result result, long clanId) {}

    private final DSLContext dsl;

    ClanGamesRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    List<Event> events() {
        return dsl.selectFrom(CLAN_GAMES_EVENTS)
                .orderBy(CLAN_GAMES_EVENTS.STARTS_AT)
                .fetch(ClanGamesRepository::event);
    }

    List<Event> eventsOverlapping(Instant from, Instant to) {
        return dsl.selectFrom(CLAN_GAMES_EVENTS)
                .where(CLAN_GAMES_EVENTS.STARTS_AT.lt(utc(to)))
                .and(CLAN_GAMES_EVENTS.ENDS_AT.gt(utc(from)))
                .orderBy(CLAN_GAMES_EVENTS.STARTS_AT)
                .fetch(ClanGamesRepository::event);
    }

    Optional<Event> event(long id) {
        return dsl.selectFrom(CLAN_GAMES_EVENTS)
                .where(CLAN_GAMES_EVENTS.ID.eq(id))
                .fetchOptional()
                .map(ClanGamesRepository::event);
    }

    void insertEvent(EventSync.ConfiguredEvent event) {
        dsl.insertInto(CLAN_GAMES_EVENTS)
                .set(CLAN_GAMES_EVENTS.STARTS_AT, utc(event.start()))
                .set(CLAN_GAMES_EVENTS.ENDS_AT, utc(event.end()))
                .set(CLAN_GAMES_EVENTS.POINTS_CAP, event.pointsCap())
                .execute();
    }

    void updateEvent(Event event) {
        dsl.update(CLAN_GAMES_EVENTS)
                .set(CLAN_GAMES_EVENTS.ENDS_AT, utc(event.end()))
                .set(CLAN_GAMES_EVENTS.POINTS_CAP, event.pointsCap())
                .where(CLAN_GAMES_EVENTS.ID.eq(event.id()))
                .execute();
    }

    Optional<StoredResult> result(long eventId, long playerId) {
        return dsl.selectFrom(CLAN_GAMES_RESULTS)
                .where(CLAN_GAMES_RESULTS.EVENT_ID.eq(eventId))
                .and(CLAN_GAMES_RESULTS.PLAYER_ID.eq(playerId))
                .fetchOptional()
                .map(row -> new StoredResult(
                        new Result(
                                new Observation(
                                        row.getBaselineValue(),
                                        row.getBaselineObservedAt().toInstant()),
                                new Observation(
                                        row.getLatestValue(),
                                        row.getLatestObservedAt().toInstant()),
                                row.getPoints()),
                        row.getClanId()));
    }

    void save(long eventId, long playerId, long clanId, Result result) {
        dsl.insertInto(CLAN_GAMES_RESULTS)
                .set(CLAN_GAMES_RESULTS.EVENT_ID, eventId)
                .set(CLAN_GAMES_RESULTS.PLAYER_ID, playerId)
                .set(CLAN_GAMES_RESULTS.CLAN_ID, clanId)
                .set(CLAN_GAMES_RESULTS.BASELINE_VALUE, result.baseline().value())
                .set(
                        CLAN_GAMES_RESULTS.BASELINE_OBSERVED_AT,
                        utc(result.baseline().at()))
                .set(CLAN_GAMES_RESULTS.LATEST_VALUE, result.latest().value())
                .set(CLAN_GAMES_RESULTS.LATEST_OBSERVED_AT, utc(result.latest().at()))
                .set(CLAN_GAMES_RESULTS.POINTS, result.points())
                .onConflict(CLAN_GAMES_RESULTS.EVENT_ID, CLAN_GAMES_RESULTS.PLAYER_ID)
                .doUpdate()
                .set(CLAN_GAMES_RESULTS.CLAN_ID, clanId)
                .set(CLAN_GAMES_RESULTS.BASELINE_VALUE, result.baseline().value())
                .set(
                        CLAN_GAMES_RESULTS.BASELINE_OBSERVED_AT,
                        utc(result.baseline().at()))
                .set(CLAN_GAMES_RESULTS.LATEST_VALUE, result.latest().value())
                .set(CLAN_GAMES_RESULTS.LATEST_OBSERVED_AT, utc(result.latest().at()))
                .set(CLAN_GAMES_RESULTS.POINTS, result.points())
                .execute();
    }

    int deleteResults(long eventId) {
        return dsl.deleteFrom(CLAN_GAMES_RESULTS)
                .where(CLAN_GAMES_RESULTS.EVENT_ID.eq(eventId))
                .execute();
    }

    private static Event event(ClanGamesEventsRecord row) {
        return new Event(
                row.getId(), row.getStartsAt().toInstant(), row.getEndsAt().toInstant(), row.getPointsCap());
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
