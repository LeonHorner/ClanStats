package app.clanstats.schema;

import static app.clanstats.jooq.Tables.WARS;
import static app.clanstats.jooq.Tables.WAR_ATTACKS;
import static app.clanstats.jooq.Tables.WAR_PARTICIPANTS;

import java.math.BigDecimal;
import org.jooq.TableField;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class WarsSchemaIT extends SchemaTest {

    @Test
    void war_ofTheSameClansAndPreparationStartTwice_isRejected() {
        war();

        assertRejectedBy("uq_wars_clans_preparation_start", () -> war());
    }

    @Test
    void war_withTheClansInTheOtherOrder_isRejected() {
        assertRejectedBy("ck_wars_clan_order", () -> war("#8YJ2Q", "#2PQ0LY"));
    }

    @Test
    void war_ofAClanAgainstItself_isRejected() {
        assertRejectedBy("ck_wars_clan_order", () -> war("#2PQ0LY", "#2PQ0LY"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"preparation", "in_war", "ended"})
    void war_withKnownState_isAccepted(String state) {
        long war = war();

        assertAccepted(() -> update(war, WARS.STATE, state));
    }

    @ParameterizedTest
    @ValueSource(strings = {"notInWar", "inWar", "warEnded", ""})
    void war_withUnknownState_isRejected(String state) {
        long war = war();

        assertRejectedBy("ck_wars_state", () -> update(war, WARS.STATE, state));
    }

    @ParameterizedTest
    @ValueSource(strings = {"clan_1", "clan_2", "tie"})
    void endedWar_withKnownWinner_isAccepted(String winner) {
        long war = war();

        assertAccepted(() -> endWith(war, winner));
    }

    @Test
    void endedWar_withUnknownWinner_isRejected() {
        long war = war();

        assertRejectedBy("ck_wars_winner", () -> endWith(war, "win"));
    }

    @Test
    void warInProgress_withWinner_isRejected() {
        long war = war();

        assertRejectedBy("ck_wars_winner_only_when_ended", () -> update(war, WARS.WINNER, "clan_1"));
    }

    @Test
    void war_startingBeforePreparation_isRejected() {
        long war = war();

        assertRejectedBy("ck_wars_time_order", () -> update(war, WARS.START_TIME, T0.minusSeconds(1)));
    }

    @Test
    void war_endingBeforeItStarts_isRejected() {
        long war = war();

        assertRejectedBy(
                "ck_wars_time_order",
                () -> update(war, WARS.END_TIME, T0.plusDays(1).minusSeconds(1)));
    }

    @Test
    void war_withTeamSizeZero_isRejected() {
        long war = war();

        assertRejectedBy("ck_wars_team_size", () -> update(war, WARS.TEAM_SIZE, 0));
    }

    @Test
    void war_withoutAttacksPerMember_isRejected() {
        long war = war();

        assertRejectedBy("ck_wars_attacks_per_member", () -> update(war, WARS.ATTACKS_PER_MEMBER, 0));
    }

    @ParameterizedTest
    @CsvSource({"-0.001", "100.001"})
    void war_withDestructionOutsideZeroToHundred_isRejected(BigDecimal destruction) {
        long war = war();

        assertRejectedBy("ck_wars_destruction", () -> update(war, WARS.CLAN_1_DESTRUCTION, destruction));
    }

    @ParameterizedTest
    @CsvSource({"0", "100"})
    void war_withDestructionAtTheBounds_isAccepted(BigDecimal destruction) {
        long war = war();

        assertAccepted(() -> update(war, WARS.CLAN_2_DESTRUCTION, destruction));
    }

    @Test
    void war_withNegativeStars_isRejected() {
        long war = war();

        assertRejectedBy("ck_wars_stars", () -> update(war, WARS.CLAN_2_STARS, -1));
    }

    @Test
    void war_withInvalidClanTag_isRejected() {
        long war = war();

        assertRejectedBy("ck_coc_tag_format", () -> update(war, WARS.CLAN_2_TAG, "#abc"));
    }

    @Test
    void participant_atMapPositionZero_isRejected() {
        long war = war();

        assertRejectedBy("ck_war_participants_map_position", () -> participant(war, "#2PQ0LY", 0));
    }

    @Test
    void participant_withInvalidTag_isRejected() {
        long war = war();

        assertRejectedBy("ck_coc_tag_format", () -> participant(war, "2PQ0LY", 1));
    }

    @Test
    void participant_twiceInTheSameWar_isRejected() {
        long war = war();
        participant(war, "#2PQ0LY", 1);

        assertRejectedBy("uq_war_participants_war_player", () -> participant(war, "#2PQ0LY", 2));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 3})
    void attack_withStarsAtTheBounds_isAccepted(int stars) {
        long war = war();

        assertAccepted(() -> attack(war, 1, stars, BigDecimal.TEN, 90));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 4})
    void attack_withStarsOutsideZeroToThree_isRejected(int stars) {
        long war = war();

        assertRejectedBy("ck_war_attacks_stars", () -> attack(war, 1, stars, BigDecimal.TEN, 90));
    }

    @ParameterizedTest
    @CsvSource({"-0.001", "100.001"})
    void attack_withDestructionOutsideZeroToHundred_isRejected(BigDecimal destruction) {
        long war = war();

        assertRejectedBy("ck_war_attacks_destruction", () -> attack(war, 1, 1, destruction, 90));
    }

    @Test
    void attack_withOrderZero_isRejected() {
        long war = war();

        assertRejectedBy("ck_war_attacks_attack_order", () -> attack(war, 0, 1, BigDecimal.TEN, 90));
    }

    @Test
    void attack_withNegativeDuration_isRejected() {
        long war = war();

        assertRejectedBy("ck_war_attacks_duration", () -> attack(war, 1, 1, BigDecimal.TEN, -1));
    }

    @Test
    void attack_withoutDuration_isAccepted() {
        long war = war();

        assertAccepted(() -> attack(war, 1, 1, BigDecimal.TEN, null));
    }

    @Test
    void attack_withTheSameOrderTwice_isRejected() {
        long war = war();
        attack(war, 1, 1, BigDecimal.TEN, 90);

        assertRejectedBy("uq_war_attacks_war_order", () -> attack(war, 1, 2, BigDecimal.TEN, 90));
    }

    private <T> void update(long war, TableField<?, T> field, T value) {
        dsl.update(WARS).set(field, value).where(WARS.ID.eq(war)).execute();
    }

    private void endWith(long war, String winner) {
        dsl.update(WARS)
                .set(WARS.STATE, "ended")
                .set(WARS.WINNER, winner)
                .where(WARS.ID.eq(war))
                .execute();
    }

    private void participant(long war, String tag, int mapPosition) {
        dsl.insertInto(WAR_PARTICIPANTS)
                .set(WAR_PARTICIPANTS.WAR_ID, war)
                .set(WAR_PARTICIPANTS.CLAN_TAG, "#2PQ0LY")
                .set(WAR_PARTICIPANTS.PLAYER_TAG, tag)
                .set(WAR_PARTICIPANTS.PLAYER_NAME, "Example Player")
                .set(WAR_PARTICIPANTS.TOWN_HALL_LEVEL, 12)
                .set(WAR_PARTICIPANTS.MAP_POSITION, mapPosition)
                .execute();
    }

    private void attack(long war, int order, int stars, BigDecimal destruction, @Nullable Integer duration) {
        dsl.insertInto(WAR_ATTACKS)
                .set(WAR_ATTACKS.WAR_ID, war)
                .set(WAR_ATTACKS.CLAN_TAG, "#2PQ0LY")
                .set(WAR_ATTACKS.ATTACK_ORDER, order)
                .set(WAR_ATTACKS.ATTACKER_TAG, "#2PQ0LY")
                .set(WAR_ATTACKS.DEFENDER_TAG, "#8YJ2Q")
                .set(WAR_ATTACKS.STARS, stars)
                .set(WAR_ATTACKS.DESTRUCTION_PERCENTAGE, destruction)
                .set(WAR_ATTACKS.DURATION_SECONDS, duration)
                .execute();
    }
}
