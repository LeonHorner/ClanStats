package app.clanstats.wars.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_WARS;
import static app.clanstats.jooq.Tables.CLAN_WAR_ATTACKS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_GROUPS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_ROUNDS;
import static app.clanstats.jooq.Tables.CLAN_WAR_PARTICIPANTS;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.excluded;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.select;

import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Stores wars with their participants and attacks. */
@Component
class WarRepository {

    private final DSLContext dsl;

    WarRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /** When the stored war was last updated, if it exists. */
    Optional<Instant> updatedAt(long clanId, Instant preparationStartTime) {
        return dsl.select(CLAN_WARS.UPDATED_AT)
                .from(CLAN_WARS)
                .where(CLAN_WARS.CLAN_ID.eq(clanId))
                .and(CLAN_WARS.PREPARATION_START_TIME.eq(utc(preparationStartTime)))
                .fetchOptional(CLAN_WARS.UPDATED_AT)
                .map(OffsetDateTime::toInstant);
    }

    /** Where a Clan War League war belongs: its group, its round and its war tag. */
    record LeagueRound(long groupId, int round, Tag warTag) {}

    /** A round of a stored league group that lists a war tag, with the group's clan. */
    record GroupRound(long groupId, Tag clanTag, int round) {}

    /**
     * Creates or updates the war and returns its id. A league war carries its {@code league} round;
     * a regular snapshot of the same war never removes it.
     */
    long upsertWar(
            long clanId,
            WarSnapshot war,
            @Nullable WarResult result,
            Instant observedAt,
            @Nullable LeagueRound league) {
        String state = state(war.state());
        String resultValue = result == null ? null : result.value();
        dsl.insertInto(CLAN_WARS)
                .set(CLAN_WARS.CLAN_ID, clanId)
                .set(CLAN_WARS.OPPONENT_TAG, war.opponent().tag().value())
                .set(CLAN_WARS.OPPONENT_NAME, war.opponent().name())
                .set(CLAN_WARS.OPPONENT_BADGE_URL, war.opponent().badgeUrl())
                .set(CLAN_WARS.STATE, state)
                .set(CLAN_WARS.TEAM_SIZE, war.teamSize())
                .set(CLAN_WARS.ATTACKS_PER_MEMBER, war.attacksPerMember())
                .set(CLAN_WARS.PREPARATION_START_TIME, utc(war.preparationStartTime()))
                .set(CLAN_WARS.START_TIME, utc(war.startTime()))
                .set(CLAN_WARS.END_TIME, utc(war.endTime()))
                .set(CLAN_WARS.CLAN_STARS, war.clan().stars())
                .set(CLAN_WARS.CLAN_DESTRUCTION, war.clan().destruction())
                .set(CLAN_WARS.OPPONENT_STARS, war.opponent().stars())
                .set(CLAN_WARS.OPPONENT_DESTRUCTION, war.opponent().destruction())
                .set(CLAN_WARS.RESULT, resultValue)
                .set(CLAN_WARS.UPDATED_AT, utc(observedAt))
                .set(CLAN_WARS.LEAGUE_GROUP_ID, league == null ? null : league.groupId())
                .set(CLAN_WARS.LEAGUE_ROUND, league == null ? null : league.round())
                .set(CLAN_WARS.WAR_TAG, league == null ? null : league.warTag().value())
                .onConflict(CLAN_WARS.CLAN_ID, CLAN_WARS.PREPARATION_START_TIME)
                .doUpdate()
                .set(CLAN_WARS.OPPONENT_NAME, excluded(CLAN_WARS.OPPONENT_NAME))
                .set(CLAN_WARS.OPPONENT_BADGE_URL, excluded(CLAN_WARS.OPPONENT_BADGE_URL))
                .set(CLAN_WARS.STATE, excluded(CLAN_WARS.STATE))
                .set(CLAN_WARS.TEAM_SIZE, excluded(CLAN_WARS.TEAM_SIZE))
                .set(CLAN_WARS.ATTACKS_PER_MEMBER, excluded(CLAN_WARS.ATTACKS_PER_MEMBER))
                .set(CLAN_WARS.START_TIME, excluded(CLAN_WARS.START_TIME))
                .set(CLAN_WARS.END_TIME, excluded(CLAN_WARS.END_TIME))
                .set(CLAN_WARS.CLAN_STARS, excluded(CLAN_WARS.CLAN_STARS))
                .set(CLAN_WARS.CLAN_DESTRUCTION, excluded(CLAN_WARS.CLAN_DESTRUCTION))
                .set(CLAN_WARS.OPPONENT_STARS, excluded(CLAN_WARS.OPPONENT_STARS))
                .set(CLAN_WARS.OPPONENT_DESTRUCTION, excluded(CLAN_WARS.OPPONENT_DESTRUCTION))
                .set(CLAN_WARS.RESULT, excluded(CLAN_WARS.RESULT))
                .set(CLAN_WARS.UPDATED_AT, excluded(CLAN_WARS.UPDATED_AT))
                .set(
                        CLAN_WARS.LEAGUE_GROUP_ID,
                        coalesce(excluded(CLAN_WARS.LEAGUE_GROUP_ID), CLAN_WARS.LEAGUE_GROUP_ID))
                .set(CLAN_WARS.LEAGUE_ROUND, coalesce(excluded(CLAN_WARS.LEAGUE_ROUND), CLAN_WARS.LEAGUE_ROUND))
                .set(CLAN_WARS.WAR_TAG, coalesce(excluded(CLAN_WARS.WAR_TAG), CLAN_WARS.WAR_TAG))
                .execute();
        return dsl.selectFrom(CLAN_WARS)
                .where(CLAN_WARS.CLAN_ID.eq(clanId))
                .and(CLAN_WARS.PREPARATION_START_TIME.eq(utc(war.preparationStartTime())))
                .fetchSingle()
                .getId();
    }

    void upsertParticipants(long warId, Side side, WarSnapshot.Team team) {
        if (team.members().isEmpty()) {
            return;
        }
        var insert = dsl.insertInto(
                CLAN_WAR_PARTICIPANTS,
                CLAN_WAR_PARTICIPANTS.WAR_ID,
                CLAN_WAR_PARTICIPANTS.SIDE,
                CLAN_WAR_PARTICIPANTS.PLAYER_TAG,
                CLAN_WAR_PARTICIPANTS.PLAYER_NAME,
                CLAN_WAR_PARTICIPANTS.TOWN_HALL_LEVEL,
                CLAN_WAR_PARTICIPANTS.MAP_POSITION);
        for (WarSnapshot.Member member : team.members()) {
            insert = insert.values(
                    warId,
                    side.value(),
                    member.tag().value(),
                    member.name(),
                    member.townHallLevel(),
                    member.mapPosition());
        }
        insert.onConflict(CLAN_WAR_PARTICIPANTS.WAR_ID, CLAN_WAR_PARTICIPANTS.PLAYER_TAG)
                .doUpdate()
                .set(CLAN_WAR_PARTICIPANTS.SIDE, excluded(CLAN_WAR_PARTICIPANTS.SIDE))
                .set(CLAN_WAR_PARTICIPANTS.PLAYER_NAME, excluded(CLAN_WAR_PARTICIPANTS.PLAYER_NAME))
                .set(CLAN_WAR_PARTICIPANTS.TOWN_HALL_LEVEL, excluded(CLAN_WAR_PARTICIPANTS.TOWN_HALL_LEVEL))
                .set(CLAN_WAR_PARTICIPANTS.MAP_POSITION, excluded(CLAN_WAR_PARTICIPANTS.MAP_POSITION))
                .execute();
    }

    void upsertAttacks(long warId, List<WarSnapshot.Attack> attacks) {
        if (attacks.isEmpty()) {
            return;
        }
        var insert = dsl.insertInto(
                CLAN_WAR_ATTACKS,
                CLAN_WAR_ATTACKS.WAR_ID,
                CLAN_WAR_ATTACKS.SIDE,
                CLAN_WAR_ATTACKS.ATTACK_ORDER,
                CLAN_WAR_ATTACKS.ATTACKER_TAG,
                CLAN_WAR_ATTACKS.DEFENDER_TAG,
                CLAN_WAR_ATTACKS.STARS,
                CLAN_WAR_ATTACKS.DESTRUCTION_PERCENTAGE,
                CLAN_WAR_ATTACKS.DURATION_SECONDS);
        for (WarSnapshot.Attack attack : attacks) {
            insert = insert.values(
                    warId,
                    attack.side().value(),
                    attack.order(),
                    attack.attacker().value(),
                    attack.defender().value(),
                    attack.stars(),
                    attack.destruction(),
                    attack.durationSeconds());
        }
        insert.onConflict(CLAN_WAR_ATTACKS.WAR_ID, CLAN_WAR_ATTACKS.ATTACK_ORDER)
                .doUpdate()
                .set(CLAN_WAR_ATTACKS.SIDE, excluded(CLAN_WAR_ATTACKS.SIDE))
                .set(CLAN_WAR_ATTACKS.ATTACKER_TAG, excluded(CLAN_WAR_ATTACKS.ATTACKER_TAG))
                .set(CLAN_WAR_ATTACKS.DEFENDER_TAG, excluded(CLAN_WAR_ATTACKS.DEFENDER_TAG))
                .set(CLAN_WAR_ATTACKS.STARS, excluded(CLAN_WAR_ATTACKS.STARS))
                .set(CLAN_WAR_ATTACKS.DESTRUCTION_PERCENTAGE, excluded(CLAN_WAR_ATTACKS.DESTRUCTION_PERCENTAGE))
                .set(CLAN_WAR_ATTACKS.DURATION_SECONDS, excluded(CLAN_WAR_ATTACKS.DURATION_SECONDS))
                .execute();
    }

    /**
     * Marks earlier regular wars of the clan that never reached the ended state as ended with an
     * unknown result: their end was not observed before the next war started. League wars overlap
     * and are followed by their war tag until they end.
     */
    int endMissedWars(long clanId, Instant preparationStartTime) {
        return dsl.update(CLAN_WARS)
                .set(CLAN_WARS.STATE, "ended")
                .setNull(CLAN_WARS.RESULT)
                .where(CLAN_WARS.CLAN_ID.eq(clanId))
                .and(CLAN_WARS.LEAGUE_GROUP_ID.isNull())
                .and(CLAN_WARS.PREPARATION_START_TIME.lt(utc(preparationStartTime)))
                .and(CLAN_WARS.STATE.ne("ended"))
                .execute();
    }

    /** When the least recently updated war prepared in {@code [from, to)} was updated, if there is one. */
    Optional<Instant> earliestUpdate(Instant from, Instant to) {
        return Optional.ofNullable(dsl.select(min(CLAN_WARS.UPDATED_AT))
                        .from(CLAN_WARS)
                        .where(CLAN_WARS.PREPARATION_START_TIME.ge(utc(from)))
                        .and(CLAN_WARS.PREPARATION_START_TIME.lt(utc(to)))
                        .fetchOne(0, OffsetDateTime.class))
                .map(OffsetDateTime::toInstant);
    }

    /** Deletes the wars prepared in {@code [from, to)} with their participants and attacks. */
    int deleteWars(Instant from, Instant to) {
        var wars = select(CLAN_WARS.ID)
                .from(CLAN_WARS)
                .where(CLAN_WARS.PREPARATION_START_TIME.ge(utc(from)))
                .and(CLAN_WARS.PREPARATION_START_TIME.lt(utc(to)));
        dsl.deleteFrom(CLAN_WAR_ATTACKS).where(CLAN_WAR_ATTACKS.WAR_ID.in(wars)).execute();
        dsl.deleteFrom(CLAN_WAR_PARTICIPANTS)
                .where(CLAN_WAR_PARTICIPANTS.WAR_ID.in(wars))
                .execute();
        return dsl.deleteFrom(CLAN_WARS)
                .where(CLAN_WARS.PREPARATION_START_TIME.ge(utc(from)))
                .and(CLAN_WARS.PREPARATION_START_TIME.lt(utc(to)))
                .execute();
    }

    /** When the stored league group was last updated, if it exists. */
    Optional<Instant> groupUpdatedAt(long clanId, YearMonth season) {
        return dsl.select(CLAN_WAR_LEAGUE_GROUPS.UPDATED_AT)
                .from(CLAN_WAR_LEAGUE_GROUPS)
                .where(CLAN_WAR_LEAGUE_GROUPS.CLAN_ID.eq(clanId))
                .and(CLAN_WAR_LEAGUE_GROUPS.SEASON.eq(season.toString()))
                .fetchOptional(CLAN_WAR_LEAGUE_GROUPS.UPDATED_AT)
                .map(OffsetDateTime::toInstant);
    }

    /** Creates or updates a clan's league group with the war tags of its rounds and returns its id. */
    long upsertGroup(long clanId, LeagueGroup group, Instant observedAt) {
        long groupId = dsl.insertInto(CLAN_WAR_LEAGUE_GROUPS)
                .set(CLAN_WAR_LEAGUE_GROUPS.CLAN_ID, clanId)
                .set(CLAN_WAR_LEAGUE_GROUPS.SEASON, group.season().toString())
                .set(CLAN_WAR_LEAGUE_GROUPS.STATE, state(group.state()))
                .set(CLAN_WAR_LEAGUE_GROUPS.UPDATED_AT, utc(observedAt))
                .onConflict(CLAN_WAR_LEAGUE_GROUPS.CLAN_ID, CLAN_WAR_LEAGUE_GROUPS.SEASON)
                .doUpdate()
                .set(CLAN_WAR_LEAGUE_GROUPS.STATE, excluded(CLAN_WAR_LEAGUE_GROUPS.STATE))
                .set(CLAN_WAR_LEAGUE_GROUPS.UPDATED_AT, excluded(CLAN_WAR_LEAGUE_GROUPS.UPDATED_AT))
                .returning(CLAN_WAR_LEAGUE_GROUPS.ID)
                .fetchSingle()
                .getId();
        for (LeagueGroup.Round round : group.rounds()) {
            for (Tag warTag : round.warTags()) {
                dsl.insertInto(CLAN_WAR_LEAGUE_ROUNDS)
                        .set(CLAN_WAR_LEAGUE_ROUNDS.GROUP_ID, groupId)
                        .set(CLAN_WAR_LEAGUE_ROUNDS.ROUND, round.number())
                        .set(CLAN_WAR_LEAGUE_ROUNDS.WAR_TAG, warTag.value())
                        .onConflictDoNothing()
                        .execute();
            }
        }
        return groupId;
    }

    /** The stored group rounds that list the war tag. */
    List<GroupRound> groupRounds(Tag warTag) {
        return dsl.select(CLAN_WAR_LEAGUE_ROUNDS.GROUP_ID, CLANS.TAG, CLAN_WAR_LEAGUE_ROUNDS.ROUND)
                .from(CLAN_WAR_LEAGUE_ROUNDS)
                .join(CLAN_WAR_LEAGUE_GROUPS)
                .on(CLAN_WAR_LEAGUE_GROUPS.ID.eq(CLAN_WAR_LEAGUE_ROUNDS.GROUP_ID))
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WAR_LEAGUE_GROUPS.CLAN_ID))
                .where(CLAN_WAR_LEAGUE_ROUNDS.WAR_TAG.eq(warTag.value()))
                .orderBy(CLAN_WAR_LEAGUE_ROUNDS.GROUP_ID)
                .fetch(r -> new GroupRound(r.value1(), new Tag(r.value2()), r.value3()));
    }

    private static String state(WarState state) {
        return switch (state) {
            case PREPARATION, ENDED -> state.name().toLowerCase(Locale.ROOT);
            case IN_WAR -> "in_war";
            case NOT_IN_WAR, UNKNOWN -> throw new IllegalArgumentException("Not a stored war state: " + state);
        };
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    /**
     * Deletes a player's war participations and attacks. Attacks against the player keep their result
     * but name {@link Tag#REMOVED_PLAYER} as the defender.
     */
    void removePlayer(Tag tag) {
        dsl.deleteFrom(CLAN_WAR_ATTACKS)
                .where(CLAN_WAR_ATTACKS.ATTACKER_TAG.eq(tag.value()))
                .execute();
        dsl.update(CLAN_WAR_ATTACKS)
                .set(CLAN_WAR_ATTACKS.DEFENDER_TAG, Tag.REMOVED_PLAYER.value())
                .where(CLAN_WAR_ATTACKS.DEFENDER_TAG.eq(tag.value()))
                .execute();
        dsl.deleteFrom(CLAN_WAR_PARTICIPANTS)
                .where(CLAN_WAR_PARTICIPANTS.PLAYER_TAG.eq(tag.value()))
                .execute();
    }
}
