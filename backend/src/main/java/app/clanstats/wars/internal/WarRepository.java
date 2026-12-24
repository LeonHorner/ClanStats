package app.clanstats.wars.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_WAR_ATTACKS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_GROUPS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_ROUNDS;
import static app.clanstats.jooq.Tables.CLAN_WAR_PARTICIPANTS;
import static app.clanstats.jooq.Tables.WARS;
import static app.clanstats.jooq.Tables.WAR_ATTACKS;
import static app.clanstats.jooq.Tables.WAR_PARTICIPANTS;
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
import org.jooq.Condition;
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

    /**
     * When the stored war was last updated, if it exists. Locks the war until the transaction ends:
     * snapshots of both of its clans can be processed at the same time.
     */
    Optional<Instant> lockAndGetUpdatedAt(WarSnapshot war) {
        return dsl.select(WARS.UPDATED_AT)
                .from(WARS)
                .where(isStored(war))
                .forUpdate()
                .fetchOptional(WARS.UPDATED_AT)
                .map(OffsetDateTime::toInstant);
    }

    /** Where a Clan War League war belongs: its season, its round and its war tag. */
    record LeagueRound(YearMonth season, int round, Tag warTag) {}

    /** A round of a stored league group that lists a war tag, with the group's clan. */
    record GroupRound(Tag clanTag, YearMonth season, int round) {}

    /**
     * Creates or updates the war and returns its id. A league war carries its {@code league} round;
     * a regular snapshot of the same war never removes it.
     */
    long upsertWar(WarSnapshot war, @Nullable WarWinner winner, Instant observedAt, @Nullable LeagueRound league) {
        dsl.insertInto(WARS)
                .set(WARS.CLAN_1_TAG, war.clan1().tag().value())
                .set(WARS.CLAN_1_NAME, war.clan1().name())
                .set(WARS.CLAN_1_BADGE_URL, war.clan1().badgeUrl())
                .set(WARS.CLAN_1_STARS, war.clan1().stars())
                .set(WARS.CLAN_1_DESTRUCTION, war.clan1().destruction())
                .set(WARS.CLAN_2_TAG, war.clan2().tag().value())
                .set(WARS.CLAN_2_NAME, war.clan2().name())
                .set(WARS.CLAN_2_BADGE_URL, war.clan2().badgeUrl())
                .set(WARS.CLAN_2_STARS, war.clan2().stars())
                .set(WARS.CLAN_2_DESTRUCTION, war.clan2().destruction())
                .set(WARS.STATE, state(war.state()))
                .set(WARS.WINNER, winner == null ? null : winner.value())
                .set(WARS.TEAM_SIZE, war.teamSize())
                .set(WARS.ATTACKS_PER_MEMBER, war.attacksPerMember())
                .set(WARS.PREPARATION_START_TIME, utc(war.preparationStartTime()))
                .set(WARS.START_TIME, utc(war.startTime()))
                .set(WARS.END_TIME, utc(war.endTime()))
                .set(WARS.LEAGUE_SEASON, league == null ? null : league.season().toString())
                .set(WARS.LEAGUE_ROUND, league == null ? null : league.round())
                .set(WARS.WAR_TAG, league == null ? null : league.warTag().value())
                .set(WARS.UPDATED_AT, utc(observedAt))
                .onConflict(WARS.CLAN_1_TAG, WARS.CLAN_2_TAG, WARS.PREPARATION_START_TIME)
                .doUpdate()
                .set(WARS.CLAN_1_NAME, excluded(WARS.CLAN_1_NAME))
                .set(WARS.CLAN_1_BADGE_URL, excluded(WARS.CLAN_1_BADGE_URL))
                .set(WARS.CLAN_1_STARS, excluded(WARS.CLAN_1_STARS))
                .set(WARS.CLAN_1_DESTRUCTION, excluded(WARS.CLAN_1_DESTRUCTION))
                .set(WARS.CLAN_2_NAME, excluded(WARS.CLAN_2_NAME))
                .set(WARS.CLAN_2_BADGE_URL, excluded(WARS.CLAN_2_BADGE_URL))
                .set(WARS.CLAN_2_STARS, excluded(WARS.CLAN_2_STARS))
                .set(WARS.CLAN_2_DESTRUCTION, excluded(WARS.CLAN_2_DESTRUCTION))
                .set(WARS.STATE, excluded(WARS.STATE))
                .set(WARS.WINNER, excluded(WARS.WINNER))
                .set(WARS.TEAM_SIZE, excluded(WARS.TEAM_SIZE))
                .set(WARS.ATTACKS_PER_MEMBER, excluded(WARS.ATTACKS_PER_MEMBER))
                .set(WARS.START_TIME, excluded(WARS.START_TIME))
                .set(WARS.END_TIME, excluded(WARS.END_TIME))
                .set(WARS.LEAGUE_SEASON, coalesce(excluded(WARS.LEAGUE_SEASON), WARS.LEAGUE_SEASON))
                .set(WARS.LEAGUE_ROUND, coalesce(excluded(WARS.LEAGUE_ROUND), WARS.LEAGUE_ROUND))
                .set(WARS.WAR_TAG, coalesce(excluded(WARS.WAR_TAG), WARS.WAR_TAG))
                .set(WARS.UPDATED_AT, excluded(WARS.UPDATED_AT))
                .execute();
        return dsl.select(WARS.ID).from(WARS).where(isStored(war)).fetchSingle().value1();
    }

    private static Condition isStored(WarSnapshot war) {
        return WARS.CLAN_1_TAG
                .eq(war.clan1().tag().value())
                .and(WARS.CLAN_2_TAG.eq(war.clan2().tag().value()))
                .and(WARS.PREPARATION_START_TIME.eq(utc(war.preparationStartTime())));
    }

    void upsertParticipants(long warId, WarSnapshot.Team team) {
        if (team.members().isEmpty()) {
            return;
        }
        var insert = dsl.insertInto(
                WAR_PARTICIPANTS,
                WAR_PARTICIPANTS.WAR_ID,
                WAR_PARTICIPANTS.CLAN_TAG,
                WAR_PARTICIPANTS.PLAYER_TAG,
                WAR_PARTICIPANTS.PLAYER_NAME,
                WAR_PARTICIPANTS.TOWN_HALL_LEVEL,
                WAR_PARTICIPANTS.MAP_POSITION);
        for (WarSnapshot.Member member : team.members()) {
            insert = insert.values(
                    warId,
                    team.tag().value(),
                    member.tag().value(),
                    member.name(),
                    member.townHallLevel(),
                    member.mapPosition());
        }
        insert.onConflict(WAR_PARTICIPANTS.WAR_ID, WAR_PARTICIPANTS.PLAYER_TAG)
                .doUpdate()
                .set(WAR_PARTICIPANTS.CLAN_TAG, excluded(WAR_PARTICIPANTS.CLAN_TAG))
                .set(WAR_PARTICIPANTS.PLAYER_NAME, excluded(WAR_PARTICIPANTS.PLAYER_NAME))
                .set(WAR_PARTICIPANTS.TOWN_HALL_LEVEL, excluded(WAR_PARTICIPANTS.TOWN_HALL_LEVEL))
                .set(WAR_PARTICIPANTS.MAP_POSITION, excluded(WAR_PARTICIPANTS.MAP_POSITION))
                .execute();
    }

    void upsertAttacks(long warId, List<WarSnapshot.Attack> attacks) {
        if (attacks.isEmpty()) {
            return;
        }
        var insert = dsl.insertInto(
                WAR_ATTACKS,
                WAR_ATTACKS.WAR_ID,
                WAR_ATTACKS.CLAN_TAG,
                WAR_ATTACKS.ATTACK_ORDER,
                WAR_ATTACKS.ATTACKER_TAG,
                WAR_ATTACKS.DEFENDER_TAG,
                WAR_ATTACKS.STARS,
                WAR_ATTACKS.DESTRUCTION_PERCENTAGE,
                WAR_ATTACKS.DURATION_SECONDS);
        for (WarSnapshot.Attack attack : attacks) {
            insert = insert.values(
                    warId,
                    attack.clan().value(),
                    attack.order(),
                    attack.attacker().value(),
                    attack.defender().value(),
                    attack.stars(),
                    attack.destruction(),
                    attack.durationSeconds());
        }
        insert.onConflict(WAR_ATTACKS.WAR_ID, WAR_ATTACKS.ATTACK_ORDER)
                .doUpdate()
                .set(WAR_ATTACKS.CLAN_TAG, excluded(WAR_ATTACKS.CLAN_TAG))
                .set(WAR_ATTACKS.ATTACKER_TAG, excluded(WAR_ATTACKS.ATTACKER_TAG))
                .set(WAR_ATTACKS.DEFENDER_TAG, excluded(WAR_ATTACKS.DEFENDER_TAG))
                .set(WAR_ATTACKS.STARS, excluded(WAR_ATTACKS.STARS))
                .set(WAR_ATTACKS.DESTRUCTION_PERCENTAGE, excluded(WAR_ATTACKS.DESTRUCTION_PERCENTAGE))
                .set(WAR_ATTACKS.DURATION_SECONDS, excluded(WAR_ATTACKS.DURATION_SECONDS))
                .execute();
    }

    /**
     * Marks earlier regular wars of the clan that never reached the ended state as ended with an
     * unknown result: their end was not observed before the next war started. League wars overlap
     * and are followed by their war tag until they end.
     */
    int endMissedWars(Tag clan, Instant preparationStartTime) {
        return dsl.update(WARS)
                .set(WARS.STATE, "ended")
                .setNull(WARS.WINNER)
                .where(WARS.CLAN_1_TAG.eq(clan.value()).or(WARS.CLAN_2_TAG.eq(clan.value())))
                .and(WARS.WAR_TAG.isNull())
                .and(WARS.PREPARATION_START_TIME.lt(utc(preparationStartTime)))
                .and(WARS.STATE.ne("ended"))
                .execute();
    }

    /** When the least recently updated war prepared in {@code [from, to)} was updated, if there is one. */
    Optional<Instant> earliestUpdate(Instant from, Instant to) {
        return Optional.ofNullable(dsl.select(min(WARS.UPDATED_AT))
                        .from(WARS)
                        .where(WARS.PREPARATION_START_TIME.ge(utc(from)))
                        .and(WARS.PREPARATION_START_TIME.lt(utc(to)))
                        .fetchOne(0, OffsetDateTime.class))
                .map(OffsetDateTime::toInstant);
    }

    /** Deletes the wars prepared in {@code [from, to)} with their participants and attacks. */
    int deleteWars(Instant from, Instant to) {
        var wars = select(WARS.ID)
                .from(WARS)
                .where(WARS.PREPARATION_START_TIME.ge(utc(from)))
                .and(WARS.PREPARATION_START_TIME.lt(utc(to)));
        dsl.deleteFrom(WAR_ATTACKS).where(WAR_ATTACKS.WAR_ID.in(wars)).execute();
        dsl.deleteFrom(WAR_PARTICIPANTS).where(WAR_PARTICIPANTS.WAR_ID.in(wars)).execute();
        return dsl.deleteFrom(WARS)
                .where(WARS.PREPARATION_START_TIME.ge(utc(from)))
                .and(WARS.PREPARATION_START_TIME.lt(utc(to)))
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

    /** Creates or updates a clan's league group with the war tags of its rounds. */
    void upsertGroup(long clanId, LeagueGroup group, Instant observedAt) {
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
    }

    /** The stored group rounds that list the war tag. */
    List<GroupRound> groupRounds(Tag warTag) {
        return dsl.select(CLANS.TAG, CLAN_WAR_LEAGUE_GROUPS.SEASON, CLAN_WAR_LEAGUE_ROUNDS.ROUND)
                .from(CLAN_WAR_LEAGUE_ROUNDS)
                .join(CLAN_WAR_LEAGUE_GROUPS)
                .on(CLAN_WAR_LEAGUE_GROUPS.ID.eq(CLAN_WAR_LEAGUE_ROUNDS.GROUP_ID))
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_WAR_LEAGUE_GROUPS.CLAN_ID))
                .where(CLAN_WAR_LEAGUE_ROUNDS.WAR_TAG.eq(warTag.value()))
                .orderBy(CLAN_WAR_LEAGUE_ROUNDS.GROUP_ID)
                .fetch(r -> new GroupRound(new Tag(r.value1()), YearMonth.parse(r.value2()), r.value3()));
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
        dsl.deleteFrom(WAR_ATTACKS)
                .where(WAR_ATTACKS.ATTACKER_TAG.eq(tag.value()))
                .execute();
        dsl.update(WAR_ATTACKS)
                .set(WAR_ATTACKS.DEFENDER_TAG, Tag.REMOVED_PLAYER.value())
                .where(WAR_ATTACKS.DEFENDER_TAG.eq(tag.value()))
                .execute();
        dsl.deleteFrom(WAR_PARTICIPANTS)
                .where(WAR_PARTICIPANTS.PLAYER_TAG.eq(tag.value()))
                .execute();
        removePlayerFromReplacedTables(tag);
    }

    /** The tables that {@code wars} replaced keep their data until a later release drops them. */
    private void removePlayerFromReplacedTables(Tag tag) {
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
