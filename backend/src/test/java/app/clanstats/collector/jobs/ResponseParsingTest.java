package app.clanstats.collector.jobs;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ResponseParsingTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static JsonNode fixture(String name) {
        return JSON.readTree(Fixtures.read(name));
    }

    @Test
    void memberTags_returnsTheTagsOfAllMembers() {
        assertThat(ResponseParsing.memberTags(fixture("clan.json")))
                .containsExactly(new Tag("#8YJ2Q"), new Tag("#9CUV"), new Tag("#P2YLQ"));
    }

    @Test
    void memberTags_ofAnEmptyClan_isEmpty() {
        assertThat(ResponseParsing.memberTags(fixture("clan-empty.json"))).isEmpty();
    }

    @Test
    void memberTags_skipsMissingAndInvalidTags() {
        var clan = JSON.readTree(
                "{\"memberList\":[{\"tag\":\"#8YJ2Q\"},{\"name\":\"no tag\"},{\"tag\":\"#INVALID\"},{\"tag\":42}]}");

        assertThat(ResponseParsing.memberTags(clan)).containsExactly(new Tag("#8YJ2Q"));
    }

    @Test
    void memberTags_withoutMemberList_isEmpty() {
        assertThat(ResponseParsing.memberTags(JSON.readTree("{}"))).isEmpty();
    }

    @Test
    void warStatus_ofAWarInProgress_hasItsTimes() {
        assertThat(ResponseParsing.warStatus(fixture("currentwar-in-war.json")))
                .isEqualTo(new WarStatus(
                        WarState.IN_WAR, Instant.parse("2026-12-13T12:00:00Z"), Instant.parse("2026-12-14T12:00:00Z")));
    }

    @Test
    void warStatus_inPreparation_hasItsTimes() {
        assertThat(ResponseParsing.warStatus(fixture("currentwar-preparation.json")))
                .isEqualTo(new WarStatus(
                        WarState.PREPARATION,
                        Instant.parse("2026-12-14T11:00:00Z"),
                        Instant.parse("2026-12-15T11:00:00Z")));
    }

    @Test
    void warStatus_withoutWar_hasNoTimes() {
        assertThat(ResponseParsing.warStatus(fixture("currentwar-not-in-war.json")))
                .isEqualTo(new WarStatus(WarState.NOT_IN_WAR, null, null));
    }

    @Test
    void warStatus_withMalformedTimes_ignoresThem() {
        var war = JSON.readTree("{\"state\":\"inWar\",\"startTime\":\"yesterday\",\"endTime\":7}");

        assertThat(ResponseParsing.warStatus(war)).isEqualTo(new WarStatus(WarState.IN_WAR, null, null));
    }

    @Test
    void leagueWarTags_listsTheWarsOfAllRoundsWithoutPlaceholders() {
        assertThat(ResponseParsing.leagueWarTags(fixture("leaguegroup.json")))
                .containsExactly(new Tag("#2Y0JQ8"), new Tag("#2Y0JQ9"), new Tag("#2Y0JUC"), new Tag("#2Y0JUV"));
    }

    @Test
    void leagueWarTags_withoutRounds_isEmpty() {
        assertThat(ResponseParsing.leagueWarTags(JSON.readTree("{}"))).isEmpty();
    }

    @Test
    void leagueGroupState_isReadLikeAWarState() {
        assertThat(ResponseParsing.leagueGroupState(fixture("leaguegroup.json")))
                .isEqualTo(WarState.IN_WAR);
        assertThat(ResponseParsing.leagueGroupState(JSON.readTree("{\"state\":\"ended\"}")))
                .isEqualTo(WarState.ENDED);
    }

    @Test
    void warClanTags_returnsBothClans() {
        assertThat(ResponseParsing.warClanTags(fixture("leaguewar.json")))
                .containsExactly(new Tag("#QQ0GG"), new Tag("#2PQ0LY"));
    }

    @Test
    void warClanTags_withoutClans_isEmpty() {
        assertThat(ResponseParsing.warClanTags(JSON.readTree("{\"state\":\"notInWar\"}")))
                .isEmpty();
    }

    @Test
    void raidStatus_ofAnOngoingWeekend_hasItsEnd() {
        assertThat(ResponseParsing.raidStatus(fixture("capitalraidseasons.json")))
                .isEqualTo(new RaidStatus(true, Instant.parse("2026-12-14T07:00:00Z")));
    }

    @Test
    void raidStatus_ofAnEndedWeekend_isNotOngoing() {
        var raids = JSON.readTree("[{\"state\":\"ended\",\"endTime\":\"20261207T070000.000Z\"}]");

        assertThat(ResponseParsing.raidStatus(raids))
                .isEqualTo(new RaidStatus(false, Instant.parse("2026-12-07T07:00:00Z")));
    }

    @Test
    void raidStatus_withoutWeekends_isNotOngoing() {
        assertThat(ResponseParsing.raidStatus(JSON.readTree("{\"items\":[]}"))).isEqualTo(new RaidStatus(false, null));
    }
}
