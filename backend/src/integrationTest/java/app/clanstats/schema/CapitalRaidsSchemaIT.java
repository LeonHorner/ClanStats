package app.clanstats.schema;

import static app.clanstats.jooq.Tables.CAPITAL_RAID_MEMBERS;
import static app.clanstats.jooq.Tables.CAPITAL_RAID_WEEKENDS;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CapitalRaidsSchemaIT extends SchemaTest {

    private long weekend(long clanId, String state, int loot) {
        return dsl.insertInto(CAPITAL_RAID_WEEKENDS)
                .set(CAPITAL_RAID_WEEKENDS.CLAN_ID, clanId)
                .set(CAPITAL_RAID_WEEKENDS.START_TIME, T0)
                .set(CAPITAL_RAID_WEEKENDS.END_TIME, T0.plusDays(3))
                .set(CAPITAL_RAID_WEEKENDS.STATE, state)
                .set(CAPITAL_RAID_WEEKENDS.CAPITAL_TOTAL_LOOT, loot)
                .set(CAPITAL_RAID_WEEKENDS.RAIDS_COMPLETED, 1)
                .set(CAPITAL_RAID_WEEKENDS.TOTAL_ATTACKS, 5)
                .set(CAPITAL_RAID_WEEKENDS.ENEMY_DISTRICTS_DESTROYED, 4)
                .set(CAPITAL_RAID_WEEKENDS.UPDATED_AT, T0)
                .returning(CAPITAL_RAID_WEEKENDS.ID)
                .fetchSingle()
                .getId();
    }

    private void member(long weekendId, String tag, int attacks) {
        dsl.insertInto(CAPITAL_RAID_MEMBERS)
                .set(CAPITAL_RAID_MEMBERS.WEEKEND_ID, weekendId)
                .set(CAPITAL_RAID_MEMBERS.PLAYER_TAG, tag)
                .set(CAPITAL_RAID_MEMBERS.PLAYER_NAME, "Example")
                .set(CAPITAL_RAID_MEMBERS.ATTACKS, attacks)
                .set(CAPITAL_RAID_MEMBERS.ATTACK_LIMIT, 5)
                .set(CAPITAL_RAID_MEMBERS.BONUS_ATTACK_LIMIT, 1)
                .set(CAPITAL_RAID_MEMBERS.CAPITAL_LOOT, 1000)
                .execute();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ongoing", "ended"})
    void weekend_withKnownState_isAccepted(String state) {
        long clan = clan("#2PQ0LY");

        assertAccepted(() -> weekend(clan, state, 1000));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ongoing", "finished", ""})
    void weekend_withUnknownState_isRejected(String state) {
        long clan = clan("#2PQ0LY");

        assertRejectedBy("ck_capital_raid_weekends_state", () -> weekend(clan, state, 1000));
    }

    @Test
    void weekend_withNegativeLoot_isRejected() {
        long clan = clan("#2PQ0LY");

        assertRejectedBy("ck_capital_raid_weekends_totals", () -> weekend(clan, "ended", -1));
    }

    @Test
    void secondWeekendOfAClanWithTheSameStart_isRejected() {
        long clan = clan("#2PQ0LY");
        weekend(clan, "ongoing", 1000);

        assertRejectedBy("uq_capital_raid_weekends_clan_start", () -> weekend(clan, "ended", 2000));
    }

    @Test
    void weekendEndingAtItsStart_isRejected() {
        long clan = clan("#2PQ0LY");

        assertRejectedBy(
                "ck_capital_raid_weekends_time_order",
                () -> dsl.insertInto(CAPITAL_RAID_WEEKENDS)
                        .set(CAPITAL_RAID_WEEKENDS.CLAN_ID, clan)
                        .set(CAPITAL_RAID_WEEKENDS.START_TIME, T0)
                        .set(CAPITAL_RAID_WEEKENDS.END_TIME, T0)
                        .set(CAPITAL_RAID_WEEKENDS.STATE, "ended")
                        .set(CAPITAL_RAID_WEEKENDS.CAPITAL_TOTAL_LOOT, 0)
                        .set(CAPITAL_RAID_WEEKENDS.RAIDS_COMPLETED, 0)
                        .set(CAPITAL_RAID_WEEKENDS.TOTAL_ATTACKS, 0)
                        .set(CAPITAL_RAID_WEEKENDS.ENEMY_DISTRICTS_DESTROYED, 0)
                        .set(CAPITAL_RAID_WEEKENDS.UPDATED_AT, T0)
                        .execute());
    }

    @Test
    void member_withNegativeAttacks_isRejected() {
        long weekend = weekend(clan("#2PQ0LY"), "ended", 1000);

        assertRejectedBy("ck_capital_raid_members_counts", () -> member(weekend, "#8YJ2Q", -1));
    }

    @Test
    void sameMemberTwiceInAWeekend_isRejected() {
        long weekend = weekend(clan("#2PQ0LY"), "ended", 1000);
        member(weekend, "#8YJ2Q", 5);

        assertRejectedBy("pk_capital_raid_members", () -> member(weekend, "#8YJ2Q", 6));
    }
}
