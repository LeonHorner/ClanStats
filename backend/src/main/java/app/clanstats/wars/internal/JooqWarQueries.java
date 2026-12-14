package app.clanstats.wars.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_WARS;
import static app.clanstats.jooq.Tables.CLAN_WAR_ATTACKS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_GROUPS;
import static app.clanstats.jooq.Tables.CLAN_WAR_PARTICIPANTS;
import static org.jooq.impl.DSL.noCondition;

import app.clanstats.coc.Tag;
import app.clanstats.jooq.tables.records.ClanWarAttacksRecord;
import app.clanstats.wars.WarQueries;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
class JooqWarQueries implements WarQueries {

    private final DSLContext dsl;

    JooqWarQueries(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<WarView> clanWars(Tag clanTag, int limit, @Nullable Instant preparedBefore, @Nullable WarType type) {
        return dsl.select(CLAN_WARS.fields())
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL, CLAN_WAR_LEAGUE_GROUPS.SEASON)
                .from(CLAN_WARS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WARS.CLAN_ID))
                .leftJoin(CLAN_WAR_LEAGUE_GROUPS)
                .on(CLAN_WAR_LEAGUE_GROUPS.ID.eq(CLAN_WARS.LEAGUE_GROUP_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(preparedBefore(preparedBefore))
                .and(type(type))
                .orderBy(CLAN_WARS.PREPARATION_START_TIME.desc())
                .limit(limit)
                .fetch(JooqWarQueries::war);
    }

    @Override
    public List<LeagueSeasonView> leagueSeasons(Tag clanTag) {
        return groups(clanTag, noCondition()).stream()
                .map(group -> LeagueTotals.season(group.season(), group.state(), leagueWars(group.id())))
                .toList();
    }

    @Override
    public Optional<LeagueSeasonDetailsView> leagueSeason(Tag clanTag, YearMonth season) {
        return groups(clanTag, CLAN_WAR_LEAGUE_GROUPS.SEASON.eq(season.toString())).stream()
                .findFirst()
                .map(group -> {
                    var wars = leagueWars(group.id());
                    return new LeagueSeasonDetailsView(
                            LeagueTotals.season(group.season(), group.state(), wars),
                            wars.stream().map(LeagueTotals.LeagueWar::war).toList(),
                            LeagueTotals.members(wars));
                });
    }

    private record Group(long id, YearMonth season, String state) {}

    private List<Group> groups(Tag clanTag, Condition condition) {
        return dsl.select(CLAN_WAR_LEAGUE_GROUPS.ID, CLAN_WAR_LEAGUE_GROUPS.SEASON, CLAN_WAR_LEAGUE_GROUPS.STATE)
                .from(CLAN_WAR_LEAGUE_GROUPS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WAR_LEAGUE_GROUPS.CLAN_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(condition)
                .orderBy(CLAN_WAR_LEAGUE_GROUPS.SEASON.desc())
                .fetch(r -> new Group(r.value1(), YearMonth.parse(r.value2()), r.value3()));
    }

    /** The group's wars in round order with the clan's participants and attacks. */
    private List<LeagueTotals.LeagueWar> leagueWars(long groupId) {
        var rows = dsl.select(CLAN_WARS.fields())
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL, CLAN_WAR_LEAGUE_GROUPS.SEASON)
                .from(CLAN_WARS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WARS.CLAN_ID))
                .join(CLAN_WAR_LEAGUE_GROUPS)
                .on(CLAN_WAR_LEAGUE_GROUPS.ID.eq(CLAN_WARS.LEAGUE_GROUP_ID))
                .where(CLAN_WARS.LEAGUE_GROUP_ID.eq(groupId))
                .orderBy(CLAN_WARS.LEAGUE_ROUND)
                .fetch();
        List<LeagueTotals.LeagueWar> wars = new ArrayList<>();
        for (Record row : rows) {
            long warId = row.get(CLAN_WARS.ID);
            var participants = dsl.select(CLAN_WAR_PARTICIPANTS.PLAYER_TAG, CLAN_WAR_PARTICIPANTS.PLAYER_NAME)
                    .from(CLAN_WAR_PARTICIPANTS)
                    .where(CLAN_WAR_PARTICIPANTS.WAR_ID.eq(warId))
                    .and(CLAN_WAR_PARTICIPANTS.SIDE.eq(Side.CLAN.value()))
                    .orderBy(CLAN_WAR_PARTICIPANTS.MAP_POSITION)
                    .fetch(r -> new LeagueTotals.Participant(new Tag(r.value1()), r.value2()));
            var attacks = dsl.select(
                            CLAN_WAR_ATTACKS.ATTACKER_TAG,
                            CLAN_WAR_ATTACKS.STARS,
                            CLAN_WAR_ATTACKS.DESTRUCTION_PERCENTAGE)
                    .from(CLAN_WAR_ATTACKS)
                    .where(CLAN_WAR_ATTACKS.WAR_ID.eq(warId))
                    .and(CLAN_WAR_ATTACKS.SIDE.eq(Side.CLAN.value()))
                    .orderBy(CLAN_WAR_ATTACKS.ATTACK_ORDER)
                    .fetch(r -> new LeagueTotals.Attack(new Tag(r.value1()), r.value2(), r.value3()));
            wars.add(new LeagueTotals.LeagueWar(war(row), participants, attacks));
        }
        return wars;
    }

    @Override
    public Optional<WarDetailsView> war(Tag clanTag, Instant preparationStartTime) {
        var row = dsl.select(CLAN_WARS.fields())
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL, CLAN_WAR_LEAGUE_GROUPS.SEASON)
                .from(CLAN_WARS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WARS.CLAN_ID))
                .leftJoin(CLAN_WAR_LEAGUE_GROUPS)
                .on(CLAN_WAR_LEAGUE_GROUPS.ID.eq(CLAN_WARS.LEAGUE_GROUP_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(CLAN_WARS.PREPARATION_START_TIME.eq(preparationStartTime.atOffset(ZoneOffset.UTC)))
                .fetchOptional();
        if (row.isEmpty()) {
            return Optional.empty();
        }
        long warId = row.get().get(CLAN_WARS.ID);
        Map<String, List<AttackView>> attacks = attacksByAttacker(warId);
        List<ParticipantView> participants = dsl.selectFrom(CLAN_WAR_PARTICIPANTS)
                .where(CLAN_WAR_PARTICIPANTS.WAR_ID.eq(warId))
                .orderBy(CLAN_WAR_PARTICIPANTS.SIDE, CLAN_WAR_PARTICIPANTS.MAP_POSITION)
                .fetch(p -> new ParticipantView(
                        p.getSide(),
                        new Tag(p.getPlayerTag()),
                        p.getPlayerName(),
                        p.getTownHallLevel(),
                        p.getMapPosition(),
                        attacks.getOrDefault(p.getPlayerTag(), List.of())));
        return Optional.of(new WarDetailsView(war(row.get()), participants));
    }

    @Override
    public List<PlayerWarView> playerWars(Tag playerTag, int limit, @Nullable Instant preparedBefore) {
        var rows = dsl.select(CLAN_WARS.fields())
                .select(
                        CLANS.TAG,
                        CLANS.NAME,
                        CLANS.BADGE_URL,
                        CLAN_WAR_LEAGUE_GROUPS.SEASON,
                        CLAN_WAR_PARTICIPANTS.MAP_POSITION)
                .from(CLAN_WAR_PARTICIPANTS)
                .join(CLAN_WARS)
                .on(CLAN_WARS.ID.eq(CLAN_WAR_PARTICIPANTS.WAR_ID))
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WARS.CLAN_ID))
                .leftJoin(CLAN_WAR_LEAGUE_GROUPS)
                .on(CLAN_WAR_LEAGUE_GROUPS.ID.eq(CLAN_WARS.LEAGUE_GROUP_ID))
                .where(CLAN_WAR_PARTICIPANTS.PLAYER_TAG.eq(playerTag.value()))
                .and(CLAN_WAR_PARTICIPANTS.SIDE.eq("clan"))
                .and(preparedBefore(preparedBefore))
                .orderBy(CLAN_WARS.PREPARATION_START_TIME.desc())
                .limit(limit)
                .fetch();
        List<PlayerWarView> wars = new ArrayList<>();
        for (Record row : rows) {
            var attacks = attacksByAttacker(row.get(CLAN_WARS.ID)).getOrDefault(playerTag.value(), List.of());
            wars.add(new PlayerWarView(war(row), row.get(CLAN_WAR_PARTICIPANTS.MAP_POSITION), attacks));
        }
        return wars;
    }

    private Map<String, List<AttackView>> attacksByAttacker(long warId) {
        return dsl
                .selectFrom(CLAN_WAR_ATTACKS)
                .where(CLAN_WAR_ATTACKS.WAR_ID.eq(warId))
                .orderBy(CLAN_WAR_ATTACKS.ATTACK_ORDER)
                .fetch()
                .stream()
                .collect(Collectors.groupingBy(
                        ClanWarAttacksRecord::getAttackerTag,
                        Collectors.mapping(
                                a -> new AttackView(
                                        a.getAttackOrder(),
                                        new Tag(a.getDefenderTag()),
                                        a.getStars(),
                                        a.getDestructionPercentage(),
                                        a.getDurationSeconds()),
                                Collectors.toList())));
    }

    private static WarView war(Record row) {
        return new WarView(
                row.get(CLAN_WARS.PREPARATION_START_TIME).toInstant(),
                row.get(CLAN_WARS.START_TIME).toInstant(),
                row.get(CLAN_WARS.END_TIME).toInstant(),
                row.get(CLAN_WARS.STATE),
                row.get(CLAN_WARS.RESULT),
                row.get(CLAN_WARS.TEAM_SIZE),
                row.get(CLAN_WARS.ATTACKS_PER_MEMBER),
                new TeamView(
                        new Tag(row.get(CLANS.TAG)),
                        row.get(CLANS.NAME),
                        row.get(CLANS.BADGE_URL),
                        row.get(CLAN_WARS.CLAN_STARS),
                        row.get(CLAN_WARS.CLAN_DESTRUCTION)),
                new TeamView(
                        new Tag(row.get(CLAN_WARS.OPPONENT_TAG)),
                        row.get(CLAN_WARS.OPPONENT_NAME),
                        row.get(CLAN_WARS.OPPONENT_BADGE_URL),
                        row.get(CLAN_WARS.OPPONENT_STARS),
                        row.get(CLAN_WARS.OPPONENT_DESTRUCTION)),
                league(row));
    }

    private static @Nullable LeagueRoundView league(Record row) {
        String season = row.get(CLAN_WAR_LEAGUE_GROUPS.SEASON);
        Integer round = row.get(CLAN_WARS.LEAGUE_ROUND);
        return season == null || round == null ? null : new LeagueRoundView(YearMonth.parse(season), round);
    }

    private static Condition type(@Nullable WarType type) {
        if (type == null) {
            return noCondition();
        }
        return switch (type) {
            case REGULAR -> CLAN_WARS.LEAGUE_GROUP_ID.isNull();
            case LEAGUE -> CLAN_WARS.LEAGUE_GROUP_ID.isNotNull();
        };
    }

    private static Condition preparedBefore(@Nullable Instant preparedBefore) {
        return preparedBefore == null
                ? noCondition()
                : CLAN_WARS.PREPARATION_START_TIME.lt(preparedBefore.atOffset(ZoneOffset.UTC));
    }
}
