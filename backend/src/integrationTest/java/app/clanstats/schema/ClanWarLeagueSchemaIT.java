package app.clanstats.schema;

import static app.clanstats.jooq.Tables.CLAN_WARS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_GROUPS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_ROUNDS;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClanWarLeagueSchemaIT extends SchemaTest {

    private long group(long clanId, String season, String state) {
        return dsl.insertInto(CLAN_WAR_LEAGUE_GROUPS)
                .set(CLAN_WAR_LEAGUE_GROUPS.CLAN_ID, clanId)
                .set(CLAN_WAR_LEAGUE_GROUPS.SEASON, season)
                .set(CLAN_WAR_LEAGUE_GROUPS.STATE, state)
                .set(CLAN_WAR_LEAGUE_GROUPS.UPDATED_AT, T0)
                .returning(CLAN_WAR_LEAGUE_GROUPS.ID)
                .fetchSingle()
                .getId();
    }

    private void round(long groupId, int round, String warTag) {
        dsl.insertInto(CLAN_WAR_LEAGUE_ROUNDS)
                .set(CLAN_WAR_LEAGUE_ROUNDS.GROUP_ID, groupId)
                .set(CLAN_WAR_LEAGUE_ROUNDS.ROUND, round)
                .set(CLAN_WAR_LEAGUE_ROUNDS.WAR_TAG, warTag)
                .execute();
    }

    private void league(long war, @Nullable Long groupId, @Nullable Integer round, @Nullable String warTag) {
        dsl.update(CLAN_WARS)
                .set(CLAN_WARS.LEAGUE_GROUP_ID, groupId)
                .set(CLAN_WARS.LEAGUE_ROUND, round)
                .set(CLAN_WARS.WAR_TAG, warTag)
                .where(CLAN_WARS.ID.eq(war))
                .execute();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12", "2027-01"})
    void group_withAMonthAsSeason_isAccepted(String season) {
        long clan = clan("#2PQ0LY");

        assertAccepted(() -> group(clan, season, "in_war"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13", "2026-1", "December", ""})
    void group_withoutAMonthAsSeason_isRejected(String season) {
        long clan = clan("#2PQ0LY");

        assertRejectedBy("ck_clan_war_league_groups_season", () -> group(clan, season, "in_war"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"inWar", "notInWar", "groupNotFound"})
    void group_withUnknownState_isRejected(String state) {
        long clan = clan("#2PQ0LY");

        assertRejectedBy("ck_clan_war_league_groups_state", () -> group(clan, "2026-12", state));
    }

    @Test
    void secondGroupOfAClanInTheSameSeason_isRejected() {
        long clan = clan("#2PQ0LY");
        group(clan, "2026-12", "in_war");

        assertRejectedBy("uq_clan_war_league_groups_clan_season", () -> group(clan, "2026-12", "ended"));
    }

    @Test
    void sameWarTagTwiceInAGroup_isRejected() {
        long group = group(clan("#2PQ0LY"), "2026-12", "in_war");
        round(group, 1, "#2Y0JQ8");

        assertRejectedBy("uq_clan_war_league_rounds_group_war_tag", () -> round(group, 2, "#2Y0JQ8"));
    }

    @Test
    void roundZero_isRejected() {
        long group = group(clan("#2PQ0LY"), "2026-12", "in_war");

        assertRejectedBy("ck_clan_war_league_rounds_round", () -> round(group, 0, "#2Y0JQ8"));
    }

    @Test
    void leagueWar_withGroupRoundAndWarTag_isAccepted() {
        long clan = clan("#2PQ0LY");
        long group = group(clan, "2026-12", "in_war");
        long war = war(clan);

        assertAccepted(() -> league(war, group, 1, "#2Y0JQ8"));
    }

    @Test
    void leagueWar_withoutWarTag_isRejected() {
        long clan = clan("#2PQ0LY");
        long group = group(clan, "2026-12", "in_war");
        long war = war(clan);

        assertRejectedBy("ck_clan_wars_league_fields", () -> league(war, group, 1, null));
    }

    @Test
    void regularWar_withARound_isRejected() {
        long war = war(clan("#2PQ0LY"));

        assertRejectedBy("ck_clan_wars_league_fields", () -> league(war, null, 1, null));
    }
}
