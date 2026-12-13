package app.clanstats.schema;

import static app.clanstats.jooq.Tables.CLAN_WARS;
import static app.clanstats.jooq.Tables.CLAN_WAR_ATTACKS;
import static app.clanstats.jooq.Tables.CLAN_WAR_PARTICIPANTS;

import java.math.BigDecimal;
import org.jooq.TableField;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ClanWarsSchemaIT extends SchemaTest {

    @Test
    void war_forTheSameClanAndPreparationStartTwice_isRejected() {
        long clan = clan("#8YJ2Q");
        war(clan);

        assertRejectedBy("uq_clan_wars_clan_preparation_start", () -> war(clan));
    }

    @ParameterizedTest
    @ValueSource(strings = {"preparation", "in_war", "ended"})
    void war_withKnownState_isAccepted(String state) {
        long war = war(clan("#8YJ2Q"));

        assertAccepted(() -> update(war, CLAN_WARS.STATE, state));
    }

    @ParameterizedTest
    @ValueSource(strings = {"notInWar", "inWar", "warEnded", ""})
    void war_withUnknownState_isRejected(String state) {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_wars_state", () -> update(war, CLAN_WARS.STATE, state));
    }

    @ParameterizedTest
    @ValueSource(strings = {"win", "lose", "tie"})
    void endedWar_withKnownResult_isAccepted(String result) {
        long war = war(clan("#8YJ2Q"));

        assertAccepted(() -> endWith(war, result));
    }

    @Test
    void endedWar_withUnknownResult_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_wars_result", () -> endWith(war, "draw"));
    }

    @Test
    void warInProgress_withResult_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_wars_result_only_when_ended", () -> update(war, CLAN_WARS.RESULT, "win"));
    }

    @Test
    void war_startingBeforePreparation_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_wars_time_order", () -> update(war, CLAN_WARS.START_TIME, T0.minusSeconds(1)));
    }

    @Test
    void war_endingBeforeItStarts_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy(
                "ck_clan_wars_time_order",
                () -> update(war, CLAN_WARS.END_TIME, T0.plusDays(1).minusSeconds(1)));
    }

    @Test
    void war_withTeamSizeZero_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_wars_team_size", () -> update(war, CLAN_WARS.TEAM_SIZE, 0));
    }

    @Test
    void war_withoutAttacksPerMember_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_wars_attacks_per_member", () -> update(war, CLAN_WARS.ATTACKS_PER_MEMBER, 0));
    }

    @ParameterizedTest
    @CsvSource({"-0.001", "100.001"})
    void war_withDestructionOutsideZeroToHundred_isRejected(BigDecimal destruction) {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_wars_destruction", () -> update(war, CLAN_WARS.CLAN_DESTRUCTION, destruction));
    }

    @ParameterizedTest
    @CsvSource({"0", "100"})
    void war_withDestructionAtTheBounds_isAccepted(BigDecimal destruction) {
        long war = war(clan("#8YJ2Q"));

        assertAccepted(() -> update(war, CLAN_WARS.OPPONENT_DESTRUCTION, destruction));
    }

    @Test
    void war_withNegativeStars_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_wars_stars", () -> update(war, CLAN_WARS.OPPONENT_STARS, -1));
    }

    @Test
    void war_withInvalidOpponentTag_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_coc_tag_format", () -> update(war, CLAN_WARS.OPPONENT_TAG, "#abc"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"clan", "opponent"})
    void participant_onAKnownSide_isAccepted(String side) {
        long war = war(clan("#8YJ2Q"));

        assertAccepted(() -> participant(war, side, "#2PQ0LY", 1));
    }

    @Test
    void participant_onAnUnknownSide_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_war_participants_side", () -> participant(war, "home", "#2PQ0LY", 1));
    }

    @Test
    void participant_atMapPositionZero_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_war_participants_map_position", () -> participant(war, "clan", "#2PQ0LY", 0));
    }

    @Test
    void participant_withInvalidTag_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_coc_tag_format", () -> participant(war, "clan", "2PQ0LY", 1));
    }

    @Test
    void participant_twiceInTheSameWar_isRejected() {
        long war = war(clan("#8YJ2Q"));
        participant(war, "clan", "#2PQ0LY", 1);

        assertRejectedBy("uq_clan_war_participants_war_player", () -> participant(war, "clan", "#2PQ0LY", 2));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 3})
    void attack_withStarsAtTheBounds_isAccepted(int stars) {
        long war = war(clan("#8YJ2Q"));

        assertAccepted(() -> attack(war, 1, stars, BigDecimal.TEN, 90));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 4})
    void attack_withStarsOutsideZeroToThree_isRejected(int stars) {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_war_attacks_stars", () -> attack(war, 1, stars, BigDecimal.TEN, 90));
    }

    @ParameterizedTest
    @CsvSource({"-0.001", "100.001"})
    void attack_withDestructionOutsideZeroToHundred_isRejected(BigDecimal destruction) {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_war_attacks_destruction", () -> attack(war, 1, 1, destruction, 90));
    }

    @Test
    void attack_withOrderZero_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_war_attacks_attack_order", () -> attack(war, 0, 1, BigDecimal.TEN, 90));
    }

    @Test
    void attack_withNegativeDuration_isRejected() {
        long war = war(clan("#8YJ2Q"));

        assertRejectedBy("ck_clan_war_attacks_duration", () -> attack(war, 1, 1, BigDecimal.TEN, -1));
    }

    @Test
    void attack_withoutDuration_isAccepted() {
        long war = war(clan("#8YJ2Q"));

        assertAccepted(() -> attack(war, 1, 1, BigDecimal.TEN, null));
    }

    @Test
    void attack_withTheSameOrderTwice_isRejected() {
        long war = war(clan("#8YJ2Q"));
        attack(war, 1, 1, BigDecimal.TEN, 90);

        assertRejectedBy("uq_clan_war_attacks_war_order", () -> attack(war, 1, 2, BigDecimal.TEN, 90));
    }

    private <T> void update(long war, TableField<?, T> field, T value) {
        dsl.update(CLAN_WARS).set(field, value).where(CLAN_WARS.ID.eq(war)).execute();
    }

    private void endWith(long war, String result) {
        dsl.update(CLAN_WARS)
                .set(CLAN_WARS.STATE, "ended")
                .set(CLAN_WARS.RESULT, result)
                .where(CLAN_WARS.ID.eq(war))
                .execute();
    }

    private void participant(long war, String side, String tag, int mapPosition) {
        dsl.insertInto(CLAN_WAR_PARTICIPANTS)
                .set(CLAN_WAR_PARTICIPANTS.WAR_ID, war)
                .set(CLAN_WAR_PARTICIPANTS.SIDE, side)
                .set(CLAN_WAR_PARTICIPANTS.PLAYER_TAG, tag)
                .set(CLAN_WAR_PARTICIPANTS.PLAYER_NAME, "Example Player")
                .set(CLAN_WAR_PARTICIPANTS.TOWN_HALL_LEVEL, 12)
                .set(CLAN_WAR_PARTICIPANTS.MAP_POSITION, mapPosition)
                .execute();
    }

    private void attack(long war, int order, int stars, BigDecimal destruction, @Nullable Integer duration) {
        dsl.insertInto(CLAN_WAR_ATTACKS)
                .set(CLAN_WAR_ATTACKS.WAR_ID, war)
                .set(CLAN_WAR_ATTACKS.SIDE, "clan")
                .set(CLAN_WAR_ATTACKS.ATTACK_ORDER, order)
                .set(CLAN_WAR_ATTACKS.ATTACKER_TAG, "#2PQ0LY")
                .set(CLAN_WAR_ATTACKS.DEFENDER_TAG, "#8YJ2Q")
                .set(CLAN_WAR_ATTACKS.STARS, stars)
                .set(CLAN_WAR_ATTACKS.DESTRUCTION_PERCENTAGE, destruction)
                .set(CLAN_WAR_ATTACKS.DURATION_SECONDS, duration)
                .execute();
    }
}
