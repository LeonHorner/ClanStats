package app.clanstats.raids.internal;

import static app.clanstats.jooq.Tables.CAPITAL_RAID_MEMBERS;
import static app.clanstats.jooq.Tables.CAPITAL_RAID_WEEKENDS;
import static org.jooq.impl.DSL.excluded;
import static org.jooq.impl.DSL.min;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

@Component
class RaidRepository {

    private final DSLContext dsl;

    RaidRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /** When the stored weekend was last updated, if it exists. */
    Optional<Instant> updatedAt(long clanId, Instant startTime) {
        return dsl.select(CAPITAL_RAID_WEEKENDS.UPDATED_AT)
                .from(CAPITAL_RAID_WEEKENDS)
                .where(CAPITAL_RAID_WEEKENDS.CLAN_ID.eq(clanId))
                .and(CAPITAL_RAID_WEEKENDS.START_TIME.eq(utc(startTime)))
                .fetchOptional(CAPITAL_RAID_WEEKENDS.UPDATED_AT)
                .map(OffsetDateTime::toInstant);
    }

    /** Creates or updates the weekend with its members; members no longer listed are removed. */
    void upsert(long clanId, RaidWeekend weekend, Instant observedAt) {
        long weekendId = dsl.insertInto(CAPITAL_RAID_WEEKENDS)
                .set(CAPITAL_RAID_WEEKENDS.CLAN_ID, clanId)
                .set(CAPITAL_RAID_WEEKENDS.START_TIME, utc(weekend.startTime()))
                .set(CAPITAL_RAID_WEEKENDS.END_TIME, utc(weekend.endTime()))
                .set(CAPITAL_RAID_WEEKENDS.STATE, weekend.ongoing() ? "ongoing" : "ended")
                .set(CAPITAL_RAID_WEEKENDS.CAPITAL_TOTAL_LOOT, weekend.capitalTotalLoot())
                .set(CAPITAL_RAID_WEEKENDS.RAIDS_COMPLETED, weekend.raidsCompleted())
                .set(CAPITAL_RAID_WEEKENDS.TOTAL_ATTACKS, weekend.totalAttacks())
                .set(CAPITAL_RAID_WEEKENDS.ENEMY_DISTRICTS_DESTROYED, weekend.enemyDistrictsDestroyed())
                .set(CAPITAL_RAID_WEEKENDS.OFFENSIVE_REWARD, weekend.offensiveReward())
                .set(CAPITAL_RAID_WEEKENDS.DEFENSIVE_REWARD, weekend.defensiveReward())
                .set(CAPITAL_RAID_WEEKENDS.UPDATED_AT, utc(observedAt))
                .onConflict(CAPITAL_RAID_WEEKENDS.CLAN_ID, CAPITAL_RAID_WEEKENDS.START_TIME)
                .doUpdate()
                .set(CAPITAL_RAID_WEEKENDS.END_TIME, excluded(CAPITAL_RAID_WEEKENDS.END_TIME))
                .set(CAPITAL_RAID_WEEKENDS.STATE, excluded(CAPITAL_RAID_WEEKENDS.STATE))
                .set(CAPITAL_RAID_WEEKENDS.CAPITAL_TOTAL_LOOT, excluded(CAPITAL_RAID_WEEKENDS.CAPITAL_TOTAL_LOOT))
                .set(CAPITAL_RAID_WEEKENDS.RAIDS_COMPLETED, excluded(CAPITAL_RAID_WEEKENDS.RAIDS_COMPLETED))
                .set(CAPITAL_RAID_WEEKENDS.TOTAL_ATTACKS, excluded(CAPITAL_RAID_WEEKENDS.TOTAL_ATTACKS))
                .set(
                        CAPITAL_RAID_WEEKENDS.ENEMY_DISTRICTS_DESTROYED,
                        excluded(CAPITAL_RAID_WEEKENDS.ENEMY_DISTRICTS_DESTROYED))
                .set(CAPITAL_RAID_WEEKENDS.OFFENSIVE_REWARD, excluded(CAPITAL_RAID_WEEKENDS.OFFENSIVE_REWARD))
                .set(CAPITAL_RAID_WEEKENDS.DEFENSIVE_REWARD, excluded(CAPITAL_RAID_WEEKENDS.DEFENSIVE_REWARD))
                .set(CAPITAL_RAID_WEEKENDS.UPDATED_AT, excluded(CAPITAL_RAID_WEEKENDS.UPDATED_AT))
                .returning(CAPITAL_RAID_WEEKENDS.ID)
                .fetchSingle()
                .getId();
        dsl.deleteFrom(CAPITAL_RAID_MEMBERS)
                .where(CAPITAL_RAID_MEMBERS.WEEKEND_ID.eq(weekendId))
                .execute();
        for (RaidWeekend.Member member : weekend.members()) {
            dsl.insertInto(CAPITAL_RAID_MEMBERS)
                    .set(CAPITAL_RAID_MEMBERS.WEEKEND_ID, weekendId)
                    .set(CAPITAL_RAID_MEMBERS.PLAYER_TAG, member.tag().value())
                    .set(CAPITAL_RAID_MEMBERS.PLAYER_NAME, member.name())
                    .set(CAPITAL_RAID_MEMBERS.ATTACKS, member.attacks())
                    .set(CAPITAL_RAID_MEMBERS.ATTACK_LIMIT, member.attackLimit())
                    .set(CAPITAL_RAID_MEMBERS.BONUS_ATTACK_LIMIT, member.bonusAttackLimit())
                    .set(CAPITAL_RAID_MEMBERS.CAPITAL_LOOT, member.capitalLoot())
                    .onConflictDoNothing()
                    .execute();
        }
    }

    /** When the clan's least recently updated weekend was updated, if it has one. */
    Optional<Instant> earliestUpdate(long clanId) {
        return Optional.ofNullable(dsl.select(min(CAPITAL_RAID_WEEKENDS.UPDATED_AT))
                        .from(CAPITAL_RAID_WEEKENDS)
                        .where(CAPITAL_RAID_WEEKENDS.CLAN_ID.eq(clanId))
                        .fetchOne(0, OffsetDateTime.class))
                .map(OffsetDateTime::toInstant);
    }

    /** Deletes the clan's weekends with their members and returns how many weekends were deleted. */
    int deleteWeekends(long clanId) {
        dsl.deleteFrom(CAPITAL_RAID_MEMBERS)
                .where(CAPITAL_RAID_MEMBERS.WEEKEND_ID.in(dsl.select(CAPITAL_RAID_WEEKENDS.ID)
                        .from(CAPITAL_RAID_WEEKENDS)
                        .where(CAPITAL_RAID_WEEKENDS.CLAN_ID.eq(clanId))))
                .execute();
        return dsl.deleteFrom(CAPITAL_RAID_WEEKENDS)
                .where(CAPITAL_RAID_WEEKENDS.CLAN_ID.eq(clanId))
                .execute();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    /** Deletes a player's Raid Weekend results. */
    void deleteMember(Tag tag) {
        dsl.deleteFrom(CAPITAL_RAID_MEMBERS)
                .where(CAPITAL_RAID_MEMBERS.PLAYER_TAG.eq(tag.value()))
                .execute();
    }
}
