package app.clanstats.schema;

import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static app.clanstats.jooq.Tables.TRACKED_CLANS;

import java.time.OffsetDateTime;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClansAndPlayersSchemaIT extends SchemaTest {

    @ParameterizedTest
    @ValueSource(strings = {"#2PQ0LY", "#0289PYLQGRJCUV", "#P"})
    void tags_inNormalizedForm_areAccepted(String tag) {
        assertAccepted(() -> trackedClan(tag, "active"));
        assertAccepted(() -> clan(tag));
        assertAccepted(() -> player(tag));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2PQ0LY", "#2pq0ly", "#2PQOLY", "#2PQ0LYA", "#", "", "#2PQ 0LY", " #2PQ0LY"})
    void trackedClanTag_notInNormalizedForm_isRejected(String tag) {
        assertRejectedBy("ck_coc_tag_format", () -> trackedClan(tag, "active"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2PQ0LY", "#2pq0ly", "#"})
    void clanTag_notInNormalizedForm_isRejected(String tag) {
        assertRejectedBy("ck_coc_tag_format", () -> clan(tag));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2PQ0LY", "#2pq0ly", "#"})
    void playerTag_notInNormalizedForm_isRejected(String tag) {
        assertRejectedBy("ck_coc_tag_format", () -> player(tag));
    }

    @Test
    void trackedClan_withDuplicateTag_isRejected() {
        trackedClan("#2PQ0LY", "active");

        assertRejectedBy("uq_tracked_clans_clan_tag", () -> trackedClan("#2PQ0LY", "inactive"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"active", "inactive"})
    void trackedClan_withKnownStatus_isAccepted(String status) {
        assertAccepted(() -> trackedClan("#2PQ0LY", status));
    }

    @ParameterizedTest
    @ValueSource(strings = {"paused", "ACTIVE", ""})
    void trackedClan_withUnknownStatus_isRejected(String status) {
        assertRejectedBy("ck_tracked_clans_status", () -> trackedClan("#2PQ0LY", status));
    }

    @Test
    void player_atTownHallOne_isAccepted() {
        assertAccepted(() -> playerAtTownHall(1));
    }

    @Test
    void player_atTownHallZero_isRejected() {
        assertRejectedBy("ck_players_town_hall_level", () -> playerAtTownHall(0));
    }

    @Test
    void secondOpenMembership_ofAPlayer_isRejected() {
        long player = player("#2PQ0LY");
        membership(clan("#8YJ2Q"), player, T0, null);
        long otherClan = clan("#9CUV");

        assertRejectedBy("uq_clan_memberships_open_player", () -> membership(otherClan, player, T0.plusHours(1), null));
    }

    @Test
    void openMembership_afterAClosedOne_isAccepted() {
        long player = player("#2PQ0LY");
        long clan = clan("#8YJ2Q");
        membership(clan, player, T0, T0.plusDays(1));

        assertAccepted(() -> membership(clan, player, T0.plusDays(2), null));
    }

    @Test
    void membership_leftBeforeItWasJoined_isRejected() {
        long player = player("#2PQ0LY");
        long clan = clan("#8YJ2Q");

        assertRejectedBy(
                "ck_clan_memberships_left_after_joined", () -> membership(clan, player, T0, T0.minusNanos(1000)));
    }

    @Test
    void membership_leftWhenItWasJoined_isAccepted() {
        long player = player("#2PQ0LY");
        long clan = clan("#8YJ2Q");

        assertAccepted(() -> membership(clan, player, T0, T0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"member", "elder", "co_leader", "leader"})
    void membership_withKnownRole_isAccepted(String role) {
        long player = player("#2PQ0LY");
        long clan = clan("#8YJ2Q");

        assertAccepted(() -> membershipWithRole(clan, player, role));
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin", "coLeader", ""})
    void membership_withUnknownRole_isRejected(String role) {
        long player = player("#2PQ0LY");
        long clan = clan("#8YJ2Q");

        assertRejectedBy("ck_clan_memberships_role", () -> membershipWithRole(clan, player, role));
    }

    private void trackedClan(String tag, String status) {
        dsl.insertInto(TRACKED_CLANS)
                .set(TRACKED_CLANS.CLAN_TAG, tag)
                .set(TRACKED_CLANS.STATUS, status)
                .set(TRACKED_CLANS.ADDED_AT, T0)
                .execute();
    }

    private void playerAtTownHall(int level) {
        dsl.insertInto(PLAYERS)
                .set(PLAYERS.TAG, "#2PQ0LY")
                .set(PLAYERS.NAME, "Example Player")
                .set(PLAYERS.TOWN_HALL_LEVEL, level)
                .set(PLAYERS.UPDATED_AT, T0)
                .execute();
    }

    private void membership(long clanId, long playerId, OffsetDateTime joinedAt, @Nullable OffsetDateTime leftAt) {
        dsl.insertInto(CLAN_MEMBERSHIPS)
                .set(CLAN_MEMBERSHIPS.CLAN_ID, clanId)
                .set(CLAN_MEMBERSHIPS.PLAYER_ID, playerId)
                .set(CLAN_MEMBERSHIPS.ROLE, "member")
                .set(CLAN_MEMBERSHIPS.JOINED_AT, joinedAt)
                .set(CLAN_MEMBERSHIPS.LEFT_AT, leftAt)
                .execute();
    }

    private void membershipWithRole(long clanId, long playerId, String role) {
        dsl.insertInto(CLAN_MEMBERSHIPS)
                .set(CLAN_MEMBERSHIPS.CLAN_ID, clanId)
                .set(CLAN_MEMBERSHIPS.PLAYER_ID, playerId)
                .set(CLAN_MEMBERSHIPS.ROLE, role)
                .set(CLAN_MEMBERSHIPS.JOINED_AT, T0)
                .execute();
    }
}
