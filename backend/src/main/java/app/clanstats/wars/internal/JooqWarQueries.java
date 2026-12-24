package app.clanstats.wars.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_GROUPS;
import static app.clanstats.jooq.Tables.WARS;
import static app.clanstats.jooq.Tables.WAR_ATTACKS;
import static app.clanstats.jooq.Tables.WAR_PARTICIPANTS;
import static org.jooq.impl.DSL.noCondition;

import app.clanstats.coc.Tag;
import app.clanstats.jooq.tables.records.WarAttacksRecord;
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
        return dsl.select(WARS.fields())
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL)
                .from(WARS)
                .join(CLANS)
                .on(takesPart())
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(preparedBefore(preparedBefore))
                .and(type(type))
                .orderBy(WARS.PREPARATION_START_TIME.desc())
                .limit(limit)
                .fetch(JooqWarQueries::war);
    }

    @Override
    public List<LeagueSeasonView> leagueSeasons(Tag clanTag) {
        return groups(clanTag, noCondition()).stream()
                .map(group -> LeagueTotals.season(group.season(), group.state(), leagueWars(clanTag, group.season())))
                .toList();
    }

    @Override
    public Optional<LeagueSeasonDetailsView> leagueSeason(Tag clanTag, YearMonth season) {
        return groups(clanTag, CLAN_WAR_LEAGUE_GROUPS.SEASON.eq(season.toString())).stream()
                .findFirst()
                .map(group -> {
                    var wars = leagueWars(clanTag, group.season());
                    return new LeagueSeasonDetailsView(
                            LeagueTotals.season(group.season(), group.state(), wars),
                            wars.stream().map(LeagueTotals.LeagueWar::war).toList(),
                            LeagueTotals.members(wars));
                });
    }

    private record Group(YearMonth season, String state) {}

    private List<Group> groups(Tag clanTag, Condition condition) {
        return dsl.select(CLAN_WAR_LEAGUE_GROUPS.SEASON, CLAN_WAR_LEAGUE_GROUPS.STATE)
                .from(CLAN_WAR_LEAGUE_GROUPS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WAR_LEAGUE_GROUPS.CLAN_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(condition)
                .orderBy(CLAN_WAR_LEAGUE_GROUPS.SEASON.desc())
                .fetch(r -> new Group(YearMonth.parse(r.value1()), r.value2()));
    }

    /** The clan's wars of the season in round order with its own participants and attacks. */
    private List<LeagueTotals.LeagueWar> leagueWars(Tag clanTag, YearMonth season) {
        var rows = dsl.select(WARS.fields())
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL)
                .from(WARS)
                .join(CLANS)
                .on(takesPart())
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(WARS.LEAGUE_SEASON.eq(season.toString()))
                .orderBy(WARS.LEAGUE_ROUND)
                .fetch();
        List<LeagueTotals.LeagueWar> wars = new ArrayList<>();
        for (Record row : rows) {
            long warId = row.get(WARS.ID);
            var participants = dsl.select(WAR_PARTICIPANTS.PLAYER_TAG, WAR_PARTICIPANTS.PLAYER_NAME)
                    .from(WAR_PARTICIPANTS)
                    .where(WAR_PARTICIPANTS.WAR_ID.eq(warId))
                    .and(WAR_PARTICIPANTS.CLAN_TAG.eq(clanTag.value()))
                    .orderBy(WAR_PARTICIPANTS.MAP_POSITION)
                    .fetch(r -> new LeagueTotals.Participant(new Tag(r.value1()), r.value2()));
            var attacks = dsl.select(WAR_ATTACKS.ATTACKER_TAG, WAR_ATTACKS.STARS, WAR_ATTACKS.DESTRUCTION_PERCENTAGE)
                    .from(WAR_ATTACKS)
                    .where(WAR_ATTACKS.WAR_ID.eq(warId))
                    .and(WAR_ATTACKS.CLAN_TAG.eq(clanTag.value()))
                    .orderBy(WAR_ATTACKS.ATTACK_ORDER)
                    .fetch(r -> new LeagueTotals.Attack(new Tag(r.value1()), r.value2(), r.value3()));
            wars.add(new LeagueTotals.LeagueWar(war(row), participants, attacks));
        }
        return wars;
    }

    @Override
    public Optional<WarDetailsView> war(Tag clanTag, Instant preparationStartTime) {
        var row = dsl.select(WARS.fields())
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL)
                .from(WARS)
                .join(CLANS)
                .on(takesPart())
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(WARS.PREPARATION_START_TIME.eq(preparationStartTime.atOffset(ZoneOffset.UTC)))
                .fetchOptional();
        if (row.isEmpty()) {
            return Optional.empty();
        }
        long warId = row.get().get(WARS.ID);
        Map<String, List<AttackView>> attacks = attacksByAttacker(warId);
        List<ParticipantView> participants = dsl.selectFrom(WAR_PARTICIPANTS)
                .where(WAR_PARTICIPANTS.WAR_ID.eq(warId))
                .orderBy(WAR_PARTICIPANTS.CLAN_TAG.eq(clanTag.value()).desc(), WAR_PARTICIPANTS.MAP_POSITION)
                .fetch(p -> new ParticipantView(
                        p.getClanTag().equals(clanTag.value()) ? "clan" : "opponent",
                        new Tag(p.getPlayerTag()),
                        p.getPlayerName(),
                        p.getTownHallLevel(),
                        p.getMapPosition(),
                        attacks.getOrDefault(p.getPlayerTag(), List.of())));
        return Optional.of(new WarDetailsView(war(row.get()), participants));
    }

    @Override
    public List<PlayerWarView> playerWars(Tag playerTag, int limit, @Nullable Instant preparedBefore) {
        var rows = dsl.select(WARS.fields())
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL, WAR_PARTICIPANTS.MAP_POSITION)
                .from(WAR_PARTICIPANTS)
                .join(WARS)
                .on(WARS.ID.eq(WAR_PARTICIPANTS.WAR_ID))
                .join(CLANS)
                .on(CLANS.TAG.eq(WAR_PARTICIPANTS.CLAN_TAG))
                .where(WAR_PARTICIPANTS.PLAYER_TAG.eq(playerTag.value()))
                .and(preparedBefore(preparedBefore))
                .orderBy(WARS.PREPARATION_START_TIME.desc())
                .limit(limit)
                .fetch();
        List<PlayerWarView> wars = new ArrayList<>();
        for (Record row : rows) {
            var attacks = attacksByAttacker(row.get(WARS.ID)).getOrDefault(playerTag.value(), List.of());
            wars.add(new PlayerWarView(war(row), row.get(WAR_PARTICIPANTS.MAP_POSITION), attacks));
        }
        return wars;
    }

    private Map<String, List<AttackView>> attacksByAttacker(long warId) {
        return dsl
                .selectFrom(WAR_ATTACKS)
                .where(WAR_ATTACKS.WAR_ID.eq(warId))
                .orderBy(WAR_ATTACKS.ATTACK_ORDER)
                .fetch()
                .stream()
                .collect(Collectors.groupingBy(
                        WarAttacksRecord::getAttackerTag,
                        Collectors.mapping(
                                a -> new AttackView(
                                        a.getAttackOrder(),
                                        new Tag(a.getDefenderTag()),
                                        a.getStars(),
                                        a.getDestructionPercentage(),
                                        a.getDurationSeconds()),
                                Collectors.toList())));
    }

    /** Joins a war with the known clans that take part in it, on either side. */
    private static Condition takesPart() {
        return CLANS.TAG.eq(WARS.CLAN_1_TAG).or(CLANS.TAG.eq(WARS.CLAN_2_TAG));
    }

    /** The war from the perspective of the clan it is joined with, whichever of the two it is. */
    private static WarView war(Record row) {
        boolean first = row.get(CLANS.TAG).equals(row.get(WARS.CLAN_1_TAG));
        String winner = row.get(WARS.WINNER);
        return new WarView(
                row.get(WARS.PREPARATION_START_TIME).toInstant(),
                row.get(WARS.START_TIME).toInstant(),
                row.get(WARS.END_TIME).toInstant(),
                row.get(WARS.STATE),
                winner == null ? null : WarWinner.fromValue(winner).resultFor(first),
                row.get(WARS.TEAM_SIZE),
                row.get(WARS.ATTACKS_PER_MEMBER),
                new TeamView(
                        new Tag(row.get(CLANS.TAG)),
                        row.get(CLANS.NAME),
                        row.get(CLANS.BADGE_URL),
                        row.get(first ? WARS.CLAN_1_STARS : WARS.CLAN_2_STARS),
                        row.get(first ? WARS.CLAN_1_DESTRUCTION : WARS.CLAN_2_DESTRUCTION)),
                new TeamView(
                        new Tag(row.get(first ? WARS.CLAN_2_TAG : WARS.CLAN_1_TAG)),
                        row.get(first ? WARS.CLAN_2_NAME : WARS.CLAN_1_NAME),
                        row.get(first ? WARS.CLAN_2_BADGE_URL : WARS.CLAN_1_BADGE_URL),
                        row.get(first ? WARS.CLAN_2_STARS : WARS.CLAN_1_STARS),
                        row.get(first ? WARS.CLAN_2_DESTRUCTION : WARS.CLAN_1_DESTRUCTION)),
                league(row));
    }

    private static @Nullable LeagueRoundView league(Record row) {
        String season = row.get(WARS.LEAGUE_SEASON);
        Integer round = row.get(WARS.LEAGUE_ROUND);
        return season == null || round == null ? null : new LeagueRoundView(YearMonth.parse(season), round);
    }

    private static Condition type(@Nullable WarType type) {
        if (type == null) {
            return noCondition();
        }
        return switch (type) {
            case REGULAR -> WARS.WAR_TAG.isNull();
            case LEAGUE -> WARS.WAR_TAG.isNotNull();
        };
    }

    private static Condition preparedBefore(@Nullable Instant preparedBefore) {
        return preparedBefore == null
                ? noCondition()
                : WARS.PREPARATION_START_TIME.lt(preparedBefore.atOffset(ZoneOffset.UTC));
    }
}
