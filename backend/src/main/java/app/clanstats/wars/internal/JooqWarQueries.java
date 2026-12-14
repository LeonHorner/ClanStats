package app.clanstats.wars.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_WARS;
import static app.clanstats.jooq.Tables.CLAN_WAR_ATTACKS;
import static app.clanstats.jooq.Tables.CLAN_WAR_PARTICIPANTS;
import static org.jooq.impl.DSL.noCondition;

import app.clanstats.coc.Tag;
import app.clanstats.jooq.tables.records.ClanWarAttacksRecord;
import app.clanstats.wars.WarQueries;
import java.time.Instant;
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
    public List<WarView> clanWars(Tag clanTag, int limit, @Nullable Instant preparedBefore) {
        return dsl.select(CLAN_WARS.fields())
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL)
                .from(CLAN_WARS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WARS.CLAN_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(preparedBefore(preparedBefore))
                .orderBy(CLAN_WARS.PREPARATION_START_TIME.desc())
                .limit(limit)
                .fetch(JooqWarQueries::war);
    }

    @Override
    public Optional<WarDetailsView> war(Tag clanTag, Instant preparationStartTime) {
        var row = dsl.select(CLAN_WARS.fields())
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL)
                .from(CLAN_WARS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WARS.CLAN_ID))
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
                .select(CLANS.TAG, CLANS.NAME, CLANS.BADGE_URL, CLAN_WAR_PARTICIPANTS.MAP_POSITION)
                .from(CLAN_WAR_PARTICIPANTS)
                .join(CLAN_WARS)
                .on(CLAN_WARS.ID.eq(CLAN_WAR_PARTICIPANTS.WAR_ID))
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WARS.CLAN_ID))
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
                        row.get(CLAN_WARS.OPPONENT_DESTRUCTION)));
    }

    private static Condition preparedBefore(@Nullable Instant preparedBefore) {
        return preparedBefore == null
                ? noCondition()
                : CLAN_WARS.PREPARATION_START_TIME.lt(preparedBefore.atOffset(ZoneOffset.UTC));
    }
}
