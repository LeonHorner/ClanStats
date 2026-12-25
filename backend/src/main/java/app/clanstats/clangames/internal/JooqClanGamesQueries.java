package app.clanstats.clangames.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_OBSERVATIONS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_RESULTS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.sum;
import static org.jooq.impl.DSL.when;

import app.clanstats.clangames.ClanGamesQueries;
import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.clangames.internal.ClanGamesRules.Observation;
import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.clans.MembershipHistory;
import app.clanstats.coc.Tag;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
class JooqClanGamesQueries implements ClanGamesQueries {

    private final DSLContext dsl;
    private final ClanGamesRepository repository;
    private final MembershipHistory memberships;
    private final Clock clock;

    JooqClanGamesQueries(DSLContext dsl, ClanGamesRepository repository, MembershipHistory memberships, Clock clock) {
        this.dsl = dsl;
        this.repository = repository;
        this.memberships = memberships;
        this.clock = clock;
    }

    @Override
    public List<EventView> events() {
        return dsl.selectFrom(CLAN_GAMES_EVENTS)
                .orderBy(CLAN_GAMES_EVENTS.STARTS_AT.desc())
                .fetch(row -> new EventView(
                        row.getStartsAt().toInstant(), row.getEndsAt().toInstant(), row.getPointsCap()));
    }

    @Override
    public List<ClanSeasonView> clanSeasons(Tag clanTag, int limit, @Nullable Instant startedBefore) {
        var atCap = when(CLAN_GAMES_RESULTS.POINTS.ge(CLAN_GAMES_EVENTS.POINTS_CAP), 1);
        var earned = when(CLAN_GAMES_RESULTS.POINTS.gt(0), 1);
        return dsl.select(
                        CLAN_GAMES_EVENTS.STARTS_AT,
                        CLAN_GAMES_EVENTS.ENDS_AT,
                        CLAN_GAMES_EVENTS.POINTS_CAP,
                        sum(CLAN_GAMES_RESULTS.POINTS),
                        count(earned),
                        count(atCap))
                .from(CLAN_GAMES_RESULTS)
                .join(CLAN_GAMES_EVENTS)
                .on(CLAN_GAMES_EVENTS.ID.eq(CLAN_GAMES_RESULTS.EVENT_ID))
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_GAMES_RESULTS.CLAN_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(startedBefore(startedBefore))
                .groupBy(CLAN_GAMES_EVENTS.ID)
                .orderBy(CLAN_GAMES_EVENTS.STARTS_AT.desc())
                .limit(limit)
                .fetch(row -> new ClanSeasonView(
                        new EventView(row.value1().toInstant(), row.value2().toInstant(), row.value3()),
                        total(row.value4()),
                        row.value5(),
                        row.value6()));
    }

    @Override
    public Optional<List<PlayerResultView>> clanResults(Tag clanTag, Instant eventStart) {
        boolean eventExists =
                dsl.fetchExists(CLAN_GAMES_EVENTS, CLAN_GAMES_EVENTS.STARTS_AT.eq(eventStart.atOffset(ZoneOffset.UTC)));
        if (!eventExists) {
            return Optional.empty();
        }
        Optional<Target> target = targets().applicable(clanTag, eventStart);
        Optional<Set<Tag>> members = memberships.membersAt(clanTag, eventStart);
        Instant eventEnd = dsl.select(CLAN_GAMES_EVENTS.ENDS_AT)
                .from(CLAN_GAMES_EVENTS)
                .where(CLAN_GAMES_EVENTS.STARTS_AT.eq(eventStart.atOffset(ZoneOffset.UTC)))
                .fetchSingle()
                .value1()
                .toInstant();
        Map<Tag, Instant> joined = memberships.joinedBetween(clanTag, eventStart, eventEnd);
        var allResults = CLAN_GAMES_RESULTS.as("all_results");
        Field<BigDecimal> pointsInAllEvents = field(select(sum(allResults.POINTS))
                .from(allResults)
                .where(allResults.PLAYER_ID.eq(CLAN_GAMES_RESULTS.PLAYER_ID)));
        return Optional.of(dsl.select(
                        PLAYERS.TAG,
                        PLAYERS.NAME,
                        CLAN_GAMES_RESULTS.POINTS,
                        CLAN_GAMES_EVENTS.POINTS_CAP,
                        CLAN_GAMES_EVENTS.ENDS_AT,
                        CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL,
                        pointsInAllEvents)
                .from(CLAN_GAMES_RESULTS)
                .join(CLAN_GAMES_EVENTS)
                .on(CLAN_GAMES_EVENTS.ID.eq(CLAN_GAMES_RESULTS.EVENT_ID))
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_GAMES_RESULTS.CLAN_ID))
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(CLAN_GAMES_RESULTS.PLAYER_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(CLAN_GAMES_EVENTS.STARTS_AT.eq(eventStart.atOffset(ZoneOffset.UTC)))
                .orderBy(CLAN_GAMES_RESULTS.POINTS.desc(), PLAYERS.NAME, PLAYERS.TAG)
                .fetch(row -> {
                    Tag player = new Tag(row.value1());
                    boolean memberAtStart = members.map(m -> m.contains(player)).orElse(true);
                    return new PlayerResultView(
                            player,
                            row.value2(),
                            row.value3(),
                            row.value3() >= row.value4(),
                            total(row.value7()),
                            target.map(t -> targetView(
                                            t,
                                            row.value3(),
                                            row.value6(),
                                            row.value5().toInstant()))
                                    .orElse(null),
                            LateJoins.of(eventStart, eventEnd, memberAtStart, joined.get(player)));
                }));
    }

    @Override
    public Optional<ClanDaysView> clanDays(Tag clanTag, Instant eventStart) {
        Optional<Event> found = dsl.selectFrom(CLAN_GAMES_EVENTS)
                .where(CLAN_GAMES_EVENTS.STARTS_AT.eq(eventStart.atOffset(ZoneOffset.UTC)))
                .fetchOptional(row -> new Event(
                        row.getId(),
                        row.getStartsAt().toInstant(),
                        row.getEndsAt().toInstant(),
                        row.getPointsCap()));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Event event = found.get();
        var results = dsl.select(
                        PLAYERS.ID,
                        PLAYERS.TAG,
                        PLAYERS.NAME,
                        CLAN_GAMES_RESULTS.BASELINE_VALUE,
                        CLAN_GAMES_RESULTS.LATEST_VALUE,
                        CLAN_GAMES_RESULTS.LATEST_OBSERVED_AT,
                        CLAN_GAMES_RESULTS.POINTS)
                .from(CLAN_GAMES_RESULTS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_GAMES_RESULTS.CLAN_ID))
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(CLAN_GAMES_RESULTS.PLAYER_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(CLAN_GAMES_RESULTS.EVENT_ID.eq(event.id()))
                .orderBy(CLAN_GAMES_RESULTS.POINTS.desc(), PLAYERS.NAME, PLAYERS.TAG)
                .fetch();
        Map<Long, List<Observation>> observations = observations(
                CLAN_GAMES_OBSERVATIONS.EVENT_ID.eq(event.id()),
                CLAN_GAMES_OBSERVATIONS.PLAYER_ID.in(results.getValues(PLAYERS.ID)),
                CLAN_GAMES_OBSERVATIONS.PLAYER_ID);
        boolean anyPoints = results.stream().anyMatch(row -> row.value7() > 0);
        if (anyPoints && observations.isEmpty()) {
            return Optional.of(new ClanDaysView(List.of(), List.of()));
        }
        List<PlayerDaysView> players = results.map(row -> new PlayerDaysView(
                new Tag(row.value2()),
                row.value3(),
                DailyPoints.of(
                        event, row.value4(), withLatest(observations.get(row.value1()), row.value5(), row.value6()))));
        return Optional.of(new ClanDaysView(days(event, players), players));
    }

    private static List<DayView> days(Event event, List<PlayerDaysView> players) {
        int count = DailyPoints.days(event);
        List<DayView> days = new ArrayList<>(count);
        for (int day = 1; day <= count; day++) {
            int index = day - 1;
            Instant start = event.start().plus(Duration.ofDays(index));
            Instant end = start.plus(Duration.ofDays(1));
            long points = players.stream()
                    .mapToLong(player -> player.pointsPerDay().get(index))
                    .sum();
            days.add(new DayView(day, start, end.isAfter(event.end()) ? event.end() : end, points));
        }
        return days;
    }

    /**
     * Observed counter values grouped by {@code key}, for example by player or by event.
     */
    private Map<Long, List<Observation>> observations(Condition first, Condition second, Field<Long> key) {
        return dsl.select(key, CLAN_GAMES_OBSERVATIONS.VALUE, CLAN_GAMES_OBSERVATIONS.OBSERVED_AT)
                .from(CLAN_GAMES_OBSERVATIONS)
                .where(first)
                .and(second)
                .fetchGroups(
                        key, row -> new Observation(row.value2(), row.value3().toInstant()));
    }

    /** The stored observations plus the latest one of the result. */
    private static List<Observation> withLatest(
            @Nullable List<Observation> observations, long latestValue, OffsetDateTime latestAt) {
        List<Observation> all = new ArrayList<>(observations == null ? List.of() : observations);
        all.add(new Observation(latestValue, latestAt.toInstant()));
        return all;
    }

    @Override
    public List<PlayerSeasonView> playerSeasons(Tag playerTag, int limit, @Nullable Instant startedBefore) {
        ClanGamesTargets targets = targets();
        var rows = dsl.select(
                        CLAN_GAMES_EVENTS.ID,
                        CLAN_GAMES_EVENTS.STARTS_AT,
                        CLAN_GAMES_EVENTS.ENDS_AT,
                        CLAN_GAMES_EVENTS.POINTS_CAP,
                        CLANS.TAG,
                        CLANS.NAME,
                        CLAN_GAMES_RESULTS.POINTS,
                        CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL,
                        CLAN_GAMES_RESULTS.BASELINE_VALUE,
                        CLAN_GAMES_RESULTS.LATEST_VALUE,
                        CLAN_GAMES_RESULTS.LATEST_OBSERVED_AT,
                        PLAYERS.ID)
                .from(CLAN_GAMES_RESULTS)
                .join(CLAN_GAMES_EVENTS)
                .on(CLAN_GAMES_EVENTS.ID.eq(CLAN_GAMES_RESULTS.EVENT_ID))
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_GAMES_RESULTS.CLAN_ID))
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(CLAN_GAMES_RESULTS.PLAYER_ID))
                .where(PLAYERS.TAG.eq(playerTag.value()))
                .and(startedBefore(startedBefore))
                .orderBy(CLAN_GAMES_EVENTS.STARTS_AT.desc())
                .limit(limit)
                .fetch();
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, List<Observation>> observations = observations(
                CLAN_GAMES_OBSERVATIONS.PLAYER_ID.eq(rows.get(0).value12()),
                CLAN_GAMES_OBSERVATIONS.EVENT_ID.in(rows.getValues(CLAN_GAMES_EVENTS.ID)),
                CLAN_GAMES_OBSERVATIONS.EVENT_ID);
        return rows.map(row -> {
            var event = new EventView(row.value2().toInstant(), row.value3().toInstant(), row.value4());
            Tag clan = new Tag(row.value5());
            boolean onlyTotalKnown = row.value7() > 0 && !observations.containsKey(row.value1());
            List<Integer> days = onlyTotalKnown
                    ? List.of()
                    : DailyPoints.of(
                            new Event(row.value1(), event.start(), event.end(), event.pointsCap()),
                            row.value9(),
                            withLatest(observations.get(row.value1()), row.value10(), row.value11()));
            return new PlayerSeasonView(
                    event,
                    clan,
                    row.value6(),
                    row.value7(),
                    row.value7() >= row.value4(),
                    playerTarget(targets, clan, event, row.value7(), row.value8()),
                    lateJoin(playerTag, clan, event),
                    days);
        });
    }

    private ClanGamesTargets targets() {
        return new ClanGamesTargets(repository.targets().stream()
                .map(TargetSync.StoredTarget::target)
                .toList());
    }

    private @Nullable TargetView playerTarget(
            ClanGamesTargets targets, Tag clan, EventView event, int points, @Nullable Integer townHallLevel) {
        return targets.applicable(clan, event.start())
                .map(target -> targetView(target, points, townHallLevel, event.end()))
                .orElse(null);
    }

    private @Nullable LateJoinView lateJoin(Tag player, Tag clan, EventView event) {
        boolean memberAtStart = memberships
                .membersAt(clan, event.start())
                .map(members -> members.contains(player))
                .orElse(true);
        return LateJoins.of(
                event.start(),
                event.end(),
                memberAtStart,
                memberships.joinedBetween(clan, event.start(), event.end()).get(player));
    }

    private TargetView targetView(Target target, int points, @Nullable Integer townHallLevel, Instant end) {
        int required = target.pointsFor(townHallLevel);
        boolean ended = !clock.instant().isBefore(end);
        return new TargetView(required, ClanGamesTargets.status(points, required, ended));
    }

    private static Condition startedBefore(@Nullable Instant startedBefore) {
        return startedBefore == null
                ? noCondition()
                : CLAN_GAMES_EVENTS.STARTS_AT.lt(startedBefore.atOffset(ZoneOffset.UTC));
    }

    private static long total(@Nullable BigDecimal sum) {
        return sum == null ? 0 : sum.longValueExact();
    }
}
