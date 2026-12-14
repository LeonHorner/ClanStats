package app.clanstats.wars.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class WarSnapshotTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Tag CLAN = new Tag("#2PQ0LY");

    private static WarSnapshot parse(String fixture, Tag clan) {
        return WarSnapshot.parse(JSON.readTree(Fixtures.read(fixture)), clan).orElseThrow();
    }

    @Test
    void parse_readsAWarInProgress() {
        var war = parse("currentwar-in-war.json", CLAN);

        assertThat(war.state()).isEqualTo(WarState.IN_WAR);
        assertThat(war.teamSize()).isEqualTo(2);
        assertThat(war.attacksPerMember()).isEqualTo(2);
        assertThat(war.preparationStartTime()).isEqualTo(Instant.parse("2026-12-12T12:00:00Z"));
        assertThat(war.startTime()).isEqualTo(Instant.parse("2026-12-13T12:00:00Z"));
        assertThat(war.endTime()).isEqualTo(Instant.parse("2026-12-14T12:00:00Z"));
        assertThat(war.clan())
                .extracting(
                        WarSnapshot.Team::tag,
                        WarSnapshot.Team::name,
                        WarSnapshot.Team::stars,
                        WarSnapshot.Team::destruction)
                .containsExactly(CLAN, "Example Clan", 3, new BigDecimal("50.0"));
        assertThat(war.clan().badgeUrl()).isEqualTo("https://example.test/badges/70/example.png");
        assertThat(war.opponent().tag()).isEqualTo(new Tag("#YYLQ2"));
        assertThat(war.clan().members())
                .containsExactly(
                        new WarSnapshot.Member(new Tag("#8YJ2Q"), "Leader Example", 16, 1),
                        new WarSnapshot.Member(new Tag("#9CUV"), "Co-Leader Example", 15, 2));
        assertThat(war.attacks())
                .containsExactly(
                        new WarSnapshot.Attack(
                                Side.CLAN, 1, new Tag("#8YJ2Q"), new Tag("#QQ0GG"), 3, new BigDecimal("100"), 120),
                        new WarSnapshot.Attack(
                                Side.OPPONENT, 2, new Tag("#RRJJ"), new Tag("#9CUV"), 2, new BigDecimal("75"), 170));
    }

    @Test
    void parse_fromTheOpponentsPerspective_swapsTheSides() {
        var war = parse("currentwar-in-war.json", new Tag("#YYLQ2"));

        assertThat(war.clan().tag()).isEqualTo(new Tag("#YYLQ2"));
        assertThat(war.opponent().tag()).isEqualTo(CLAN);
        assertThat(war.attacks()).extracting(WarSnapshot.Attack::side).containsExactly(Side.OPPONENT, Side.CLAN);
    }

    @Test
    void parse_ofAPreparationDay_hasNoAttacks() {
        var war = parse("currentwar-preparation.json", CLAN);

        assertThat(war.state()).isEqualTo(WarState.PREPARATION);
        assertThat(war.attacks()).isEmpty();
        assertThat(war.clan().members()).isEmpty();
    }

    @Test
    void parse_ofAnEndedWar_readsTheFinalState() {
        var war = parse("currentwar-ended.json", CLAN);

        assertThat(war.state()).isEqualTo(WarState.ENDED);
        assertThat(war.attacks()).hasSize(3);
    }

    @ParameterizedTest
    @ValueSource(strings = {"currentwar-not-in-war.json"})
    void parse_withoutWar_isEmpty(String fixture) {
        assertThat(WarSnapshot.parse(JSON.readTree(Fixtures.read(fixture)), CLAN))
                .isEmpty();
    }

    @Test
    void parse_ofAnotherClansWar_isEmpty() {
        assertThat(WarSnapshot.parse(JSON.readTree(Fixtures.read("currentwar-in-war.json")), new Tag("#P2YLQ")))
                .isEmpty();
    }

    @Test
    void parse_withMissingTimes_isEmpty() {
        var war = JSON.readTree(
                Fixtures.read("currentwar-in-war.json").replace("\"endTime\": \"20261214T120000.000Z\",", ""));

        assertThat(WarSnapshot.parse(war, CLAN)).isEmpty();
    }

    @Test
    void parse_skipsIncompleteMembersAndAttacks() {
        var war = JSON.readTree(Fixtures.read("currentwar-in-war.json")
                .replace("\"mapPosition\": 2,", "")
                .replace("\"order\": 1,", ""));

        var parsed = WarSnapshot.parse(war, CLAN).orElseThrow();

        assertThat(parsed.clan().members()).extracting(WarSnapshot.Member::tag).containsExactly(new Tag("#8YJ2Q"));
        assertThat(parsed.attacks()).extracting(WarSnapshot.Attack::order).containsExactly(2);
    }

    @ParameterizedTest
    @CsvSource({
        "3, 2, 50.0, 90.0, WIN",
        "2, 3, 90.0, 50.0, LOSE",
        "3, 3, 60.1, 60.0, WIN",
        "3, 3, 60.0, 60.1, LOSE",
        "3, 3, 60.0, 60.0, TIE",
        "0, 0, 0, 0, TIE"
    })
    void result_comparesStarsThenDestruction(
            int clanStars,
            int opponentStars,
            BigDecimal clanDestruction,
            BigDecimal opponentDestruction,
            WarResult result) {
        assertThat(WarResult.of(clanStars, opponentStars, clanDestruction, opponentDestruction))
                .isEqualTo(result);
    }

    @Test
    void storedValues_matchTheDatabaseConstraints() {
        assertThat(Side.values()).extracting(Side::value).containsExactly("clan", "opponent");
        assertThat(WarResult.values()).extracting(WarResult::value).containsExactly("win", "lose", "tie");
    }

    @Test
    void parseLeague_withoutAttacksPerMember_allowsOneAttack() {
        var war = WarSnapshot.parseLeague(JSON.readTree(Fixtures.read("leaguewar.json")), CLAN)
                .orElseThrow();

        assertThat(war.attacksPerMember()).isEqualTo(1);
        assertThat(war.state()).isEqualTo(WarState.ENDED);
        assertThat(war.clan().tag()).isEqualTo(CLAN);
        assertThat(war.opponent().tag()).isEqualTo(new Tag("#QQ0GG"));
        assertThat(war.attacks())
                .extracting(WarSnapshot.Attack::side, WarSnapshot.Attack::attacker)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(Side.CLAN, new Tag("#8YJ2Q")),
                        org.assertj.core.groups.Tuple.tuple(Side.OPPONENT, new Tag("#RRJJ")));
    }

    @Test
    void parseLeague_withAttacksPerMember_keepsIt() {
        var war = WarSnapshot.parseLeague(JSON.readTree(Fixtures.read("currentwar-in-war.json")), CLAN)
                .orElseThrow();

        assertThat(war.attacksPerMember()).isEqualTo(2);
    }

    @Test
    void parse_ofARegularWarWithoutAttacksPerMember_isEmpty() {
        assertThat(WarSnapshot.parse(JSON.readTree(Fixtures.read("leaguewar.json")), CLAN))
                .isEmpty();
    }
}
