package app.clanstats.clangames.internal;

import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_OBSERVATIONS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_RESULTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_TARGETS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_TARGET_TOWN_HALLS;
import static org.jooq.impl.DSL.min;

import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.clangames.internal.ClanGamesRules.Observation;
import app.clanstats.clangames.internal.ClanGamesRules.Result;
import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.clangames.internal.ClanGamesTargets.TownHallPoints;
import app.clanstats.clangames.internal.TargetSync.StoredTarget;
import app.clanstats.coc.Tag;
import app.clanstats.jooq.tables.records.ClanGamesEventsRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Stores Clan Games events, targets and results. */
@Component
class ClanGamesRepository {

    /**
     * A stored result with the clan the player belonged to at the latest observation and the Town
     * Hall level at the baseline observation (null if unknown).
     */
    record StoredResult(
            Result result, long clanId, @Nullable Integer baselineTownHallLevel) {}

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

    /** Deletes an event with the baselines already observed for it. */
    void deleteEvent(Event event) {
        deleteResults(event.id());
        dsl.deleteFrom(CLAN_GAMES_EVENTS)
                .where(CLAN_GAMES_EVENTS.ID.eq(event.id()))
                .execute();
    }

    List<StoredTarget> targets() {
        Map<Long, List<TownHallPoints>> townHalls = dsl.selectFrom(CLAN_GAMES_TARGET_TOWN_HALLS)
                .orderBy(CLAN_GAMES_TARGET_TOWN_HALLS.FROM_LEVEL)
                .fetchGroups(
                        CLAN_GAMES_TARGET_TOWN_HALLS.TARGET_ID,
                        row -> new TownHallPoints(row.getFromLevel(), row.getPoints()));
        return dsl.selectFrom(CLAN_GAMES_TARGETS)
                .orderBy(CLAN_GAMES_TARGETS.VALID_FROM, CLAN_GAMES_TARGETS.ID)
                .fetch(row -> new StoredTarget(
                        row.getId(),
                        new Target(
                                row.getClanTag() == null ? null : new Tag(row.getClanTag()),
                                row.getValidFrom().toInstant(),
                                row.getPoints(),
                                townHalls.getOrDefault(row.getId(), List.of()))));
    }

    void insertTarget(Target target) {
        long id = dsl.insertInto(CLAN_GAMES_TARGETS)
                .set(
                        CLAN_GAMES_TARGETS.CLAN_TAG,
                        target.clan() == null ? null : target.clan().value())
                .set(CLAN_GAMES_TARGETS.VALID_FROM, utc(target.validFrom()))
                .set(CLAN_GAMES_TARGETS.POINTS, target.points())
                .returning(CLAN_GAMES_TARGETS.ID)
                .fetchSingle()
                .getId();
        insertTownHalls(id, target);
    }

    void updateTarget(StoredTarget stored) {
        dsl.update(CLAN_GAMES_TARGETS)
                .set(CLAN_GAMES_TARGETS.POINTS, stored.target().points())
                .where(CLAN_GAMES_TARGETS.ID.eq(stored.id()))
                .execute();
        dsl.deleteFrom(CLAN_GAMES_TARGET_TOWN_HALLS)
                .where(CLAN_GAMES_TARGET_TOWN_HALLS.TARGET_ID.eq(stored.id()))
                .execute();
        insertTownHalls(stored.id(), stored.target());
    }

    private void insertTownHalls(long targetId, Target target) {
        for (TownHallPoints entry : target.townHalls()) {
            dsl.insertInto(CLAN_GAMES_TARGET_TOWN_HALLS)
                    .set(CLAN_GAMES_TARGET_TOWN_HALLS.TARGET_ID, targetId)
                    .set(CLAN_GAMES_TARGET_TOWN_HALLS.FROM_LEVEL, entry.fromLevel())
                    .set(CLAN_GAMES_TARGET_TOWN_HALLS.POINTS, entry.points())
                    .execute();
        }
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
                        row.getClanId(),
                        row.getBaselineTownHallLevel()));
    }

    void save(long eventId, long playerId, StoredResult stored) {
        Result result = stored.result();
        long clanId = stored.clanId();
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
                .set(CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL, stored.baselineTownHallLevel())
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
                .set(CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL, stored.baselineTownHallLevel())
                .execute();
    }

    /**
     * Stores an observed counter value of a player during an event, unless the latest earlier
     * observation already had that value.
     */
    void addObservation(long eventId, long playerId, Observation observation) {
        Long previous = dsl.select(CLAN_GAMES_OBSERVATIONS.VALUE)
                .from(CLAN_GAMES_OBSERVATIONS)
                .where(CLAN_GAMES_OBSERVATIONS.EVENT_ID.eq(eventId))
                .and(CLAN_GAMES_OBSERVATIONS.PLAYER_ID.eq(playerId))
                .and(CLAN_GAMES_OBSERVATIONS.OBSERVED_AT.le(utc(observation.at())))
                .orderBy(CLAN_GAMES_OBSERVATIONS.OBSERVED_AT.desc())
                .limit(1)
                .fetchOne(CLAN_GAMES_OBSERVATIONS.VALUE);
        if (previous != null && previous == observation.value()) {
            return;
        }
        dsl.insertInto(CLAN_GAMES_OBSERVATIONS)
                .set(CLAN_GAMES_OBSERVATIONS.EVENT_ID, eventId)
                .set(CLAN_GAMES_OBSERVATIONS.PLAYER_ID, playerId)
                .set(CLAN_GAMES_OBSERVATIONS.OBSERVED_AT, utc(observation.at()))
                .set(CLAN_GAMES_OBSERVATIONS.VALUE, observation.value())
                .onConflictDoNothing()
                .execute();
    }

    /** When the oldest baseline of the event's results was observed, if it has results. */
    Optional<Instant> earliestBaseline(long eventId) {
        return Optional.ofNullable(dsl.select(min(CLAN_GAMES_RESULTS.BASELINE_OBSERVED_AT))
                        .from(CLAN_GAMES_RESULTS)
                        .where(CLAN_GAMES_RESULTS.EVENT_ID.eq(eventId))
                        .fetchOne(0, OffsetDateTime.class))
                .map(OffsetDateTime::toInstant);
    }

    /** Deletes the results and observations of an event. */
    int deleteResults(long eventId) {
        dsl.deleteFrom(CLAN_GAMES_OBSERVATIONS)
                .where(CLAN_GAMES_OBSERVATIONS.EVENT_ID.eq(eventId))
                .execute();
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
