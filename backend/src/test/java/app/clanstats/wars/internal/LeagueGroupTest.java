package app.clanstats.wars.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class LeagueGroupTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Tag CLAN = new Tag("#2PQ0LY");

    private static JsonNode group() {
        return JSON.readTree(Fixtures.read("leaguegroup.json"));
    }

    private static JsonNode groupWith(String from, String to) {
        return JSON.readTree(Fixtures.read("leaguegroup.json").replace(from, to));
    }

    @Test
    void parse_readsSeasonStateAndTheTrackedClan() {
        var group = LeagueGroup.parse(group(), CLAN).orElseThrow();

        assertThat(group.season()).isEqualTo(YearMonth.of(2026, 12));
        assertThat(group.state()).isEqualTo(WarState.IN_WAR);
        assertThat(group.clan())
                .isEqualTo(new LeagueGroup.Team(CLAN, "Example Clan", "https://example.test/badges/200/example.png"));
    }

    @Test
    void parse_numbersTheRoundsAndSkipsWarsNotSetUpYet() {
        var group = LeagueGroup.parse(group(), CLAN).orElseThrow();

        assertThat(group.rounds())
                .containsExactly(
                        new LeagueGroup.Round(1, List.of(new Tag("#2Y0JQ8"), new Tag("#2Y0JQ9"))),
                        new LeagueGroup.Round(2, List.of(new Tag("#2Y0JUC"), new Tag("#2Y0JUV"))),
                        new LeagueGroup.Round(3, List.of()));
    }

    @Test
    void parse_ofAClanNotInTheGroup_isEmpty() {
        assertThat(LeagueGroup.parse(group(), new Tag("#P2YLQ"))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13", "December", ""})
    void parse_withoutAValidSeason_isEmpty(String season) {
        assertThat(LeagueGroup.parse(groupWith("\"2026-12\"", "\"" + season + "\""), CLAN))
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"groupNotFound", "notInWar"})
    void parse_withoutALeagueState_isEmpty(String state) {
        assertThat(LeagueGroup.parse(groupWith("\"inWar\"", "\"" + state + "\""), CLAN))
                .isEmpty();
    }

    @Test
    void parse_ofAGroupInPreparation_hasThePreparationState() {
        assertThat(LeagueGroup.parse(groupWith("\"inWar\"", "\"preparation\""), CLAN))
                .get()
                .extracting(LeagueGroup::state)
                .isEqualTo(WarState.PREPARATION);
    }

    @Test
    void parse_ofTheClanWithoutName_isEmpty() {
        assertThat(LeagueGroup.parse(groupWith("\"name\": \"Example Clan\",", ""), CLAN))
                .isEmpty();
    }

    @Test
    void parse_ofAClanWithOnlyASmallBadge_usesIt() {
        assertThat(LeagueGroup.parse(group(), new Tag("#QQ0GG")))
                .get()
                .extracting(group -> group.clan().badgeUrl())
                .isEqualTo("https://example.test/badges/70/opponent.png");
    }
}
