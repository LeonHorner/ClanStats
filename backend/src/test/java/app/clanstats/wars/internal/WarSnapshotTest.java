package app.clanstats.wars.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class WarSnapshotTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Tag CLAN = new Tag("#2PQ0LY");
    private static final Tag OPPONENT = new Tag("#YYLQ2");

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
        assertThat(war.clan1())
                .extracting(
                        WarSnapshot.Team::tag,
                        WarSnapshot.Team::name,
                        WarSnapshot.Team::stars,
                        WarSnapshot.Team::destruction)
                .containsExactly(CLAN, "Example Clan", 3, new BigDecimal("50.0"));
        assertThat(war.clan1().badgeUrl()).isEqualTo("https://example.test/badges/70/example.png");
        assertThat(war.clan2().tag()).isEqualTo(new Tag("#YYLQ2"));
        assertThat(war.clan1().members())
                .containsExactly(
                        new WarSnapshot.Member(new Tag("#8YJ2Q"), "Leader Example", 16, 1),
                        new WarSnapshot.Member(new Tag("#9CUV"), "Co-Leader Example", 15, 2));
        assertThat(war.attacks())
                .containsExactly(
                        new WarSnapshot.Attack(
                                CLAN, 1, new Tag("#8YJ2Q"), new Tag("#QQ0GG"), 3, new BigDecimal("100"), 120),
                        new WarSnapshot.Attack(
                                OPPONENT, 2, new Tag("#RRJJ"), new Tag("#9CUV"), 2, new BigDecimal("75"), 170));
    }

    @Test
    void parse_forEitherClan_readsTheSameWar() {
        assertThat(parse("currentwar-in-war.json", OPPONENT)).isEqualTo(parse("currentwar-in-war.json", CLAN));
    }

    @Test
    void parse_withTheSidesOfTheResponseSwapped_readsTheSameWar() {
        var swapped = JSON.readTree(Fixtures.read("currentwar-in-war.json")
                .replace("\"clan\":", "\"{other}\":")
                .replace("\"opponent\":", "\"clan\":")
                .replace("\"{other}\":", "\"opponent\":"));

        assertThat(WarSnapshot.parse(swapped, CLAN)).contains(parse("currentwar-in-war.json", CLAN));
    }

    @Test
    void parse_ofAClanAgainstItself_isEmpty() {
        var war = JSON.readTree(Fixtures.read("currentwar-in-war.json").replace("#YYLQ2", "#2PQ0LY"));

        assertThat(WarSnapshot.parse(war, CLAN)).isEmpty();
    }

    @Test
    void team_isTheClanWithTheTag() {
        var war = parse("currentwar-in-war.json", CLAN);

        assertThat(war.team(CLAN).tag()).isEqualTo(CLAN);
        assertThat(war.team(OPPONENT).tag()).isEqualTo(OPPONENT);
    }

    @Test
    void parse_ofAPreparationDay_hasNoAttacks() {
        var war = parse("currentwar-preparation.json", CLAN);

        assertThat(war.state()).isEqualTo(WarState.PREPARATION);
        assertThat(war.attacks()).isEmpty();
        assertThat(war.clan1().members()).isEmpty();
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

        assertThat(parsed.clan1().members()).extracting(WarSnapshot.Member::tag).containsExactly(new Tag("#8YJ2Q"));
        assertThat(parsed.attacks()).extracting(WarSnapshot.Attack::order).containsExactly(2);
    }

    @Test
    void parseLeague_withoutAttacksPerMember_allowsOneAttack() {
        var war = WarSnapshot.parseLeague(JSON.readTree(Fixtures.read("leaguewar.json")), CLAN)
                .orElseThrow();

        assertThat(war.attacksPerMember()).isEqualTo(1);
        assertThat(war.state()).isEqualTo(WarState.ENDED);
        assertThat(war.clan1().tag()).isEqualTo(CLAN);
        assertThat(war.clan2().tag()).isEqualTo(new Tag("#QQ0GG"));
        assertThat(war.attacks())
                .extracting(WarSnapshot.Attack::clan, WarSnapshot.Attack::attacker)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(CLAN, new Tag("#8YJ2Q")),
                        org.assertj.core.groups.Tuple.tuple(new Tag("#QQ0GG"), new Tag("#RRJJ")));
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
