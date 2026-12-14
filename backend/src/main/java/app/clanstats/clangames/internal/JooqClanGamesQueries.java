package app.clanstats.clangames.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_RESULTS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.sum;
import static org.jooq.impl.DSL.when;

import app.clanstats.clangames.ClanGamesQueries;
import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.clans.MembershipHistory;
import app.clanstats.coc.Tag;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jooq.Condition;
import org.jooq.DSLContext;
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
        Optional<Set<Tag>> members = target.isPresent() ? memberships.membersAt(clanTag, eventStart) : Optional.empty();
        return Optional.of(dsl.select(
                        PLAYERS.TAG,
                        PLAYERS.NAME,
                        CLAN_GAMES_RESULTS.POINTS,
                        CLAN_GAMES_EVENTS.POINTS_CAP,
                        CLAN_GAMES_EVENTS.ENDS_AT,
                        CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL)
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
                    boolean joinedLate = members.map(m -> !m.contains(player)).orElse(false);
                    return new PlayerResultView(
                            player,
                            row.value2(),
                            row.value3(),
                            row.value3() >= row.value4(),
                            target.map(t -> targetView(
                                            t,
                                            row.value3(),
                                            row.value6(),
                                            joinedLate,
                                            row.value5().toInstant()))
                                    .orElse(null));
                }));
    }

    @Override
    public List<PlayerSeasonView> playerSeasons(Tag playerTag, int limit, @Nullable Instant startedBefore) {
        ClanGamesTargets targets = targets();
        return dsl.select(
                        CLAN_GAMES_EVENTS.STARTS_AT,
                        CLAN_GAMES_EVENTS.ENDS_AT,
                        CLAN_GAMES_EVENTS.POINTS_CAP,
                        CLANS.TAG,
                        CLANS.NAME,
                        CLAN_GAMES_RESULTS.POINTS,
                        CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL)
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
                .fetch(row -> {
                    var event =
                            new EventView(row.value1().toInstant(), row.value2().toInstant(), row.value3());
                    Tag clan = new Tag(row.value4());
                    return new PlayerSeasonView(
                            event,
                            clan,
                            row.value5(),
                            row.value6(),
                            row.value6() >= row.value3(),
                            playerTarget(targets, playerTag, clan, event, row.value6(), row.value7()));
                });
    }

    private ClanGamesTargets targets() {
        return new ClanGamesTargets(repository.targets().stream()
                .map(TargetSync.StoredTarget::target)
                .toList());
    }

    private @Nullable TargetView playerTarget(
            ClanGamesTargets targets,
            Tag player,
            Tag clan,
            EventView event,
            int points,
            @Nullable Integer townHallLevel) {
        return targets.applicable(clan, event.start())
                .map(target -> {
                    boolean joinedLate = memberships
                            .membersAt(clan, event.start())
                            .map(members -> !members.contains(player))
                            .orElse(false);
                    return targetView(target, points, townHallLevel, joinedLate, event.end());
                })
                .orElse(null);
    }

    private TargetView targetView(
            Target target, int points, @Nullable Integer townHallLevel, boolean joinedLate, Instant end) {
        int required = target.pointsFor(townHallLevel);
        boolean ended = !clock.instant().isBefore(end);
        return new TargetView(required, ClanGamesTargets.status(points, required, joinedLate, ended));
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
