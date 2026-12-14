package app.clanstats.raids.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class RaidWeekendTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static List<RaidWeekend> parse(String json) {
        return RaidWeekend.parseAll(JSON.readTree(json));
    }

    private static List<RaidWeekend> fixture() {
        return parse(Fixtures.read("capitalraidseasons.json"));
    }

    @Test
    void parseAll_readsTheWeekendsNewestFirst() {
        assertThat(fixture())
                .extracting(RaidWeekend::startTime, RaidWeekend::endTime, RaidWeekend::ongoing)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(
                                Instant.parse("2026-12-11T07:00:00Z"), Instant.parse("2026-12-14T07:00:00Z"), true),
                        org.assertj.core.groups.Tuple.tuple(
                                Instant.parse("2026-12-04T07:00:00Z"), Instant.parse("2026-12-07T07:00:00Z"), false));
    }

    @Test
    void parseAll_readsTheTotalsAndRewardsOfAnEndedWeekend() {
        var ended = fixture().get(1);

        assertThat(List.of(
                        ended.capitalTotalLoot(),
                        ended.raidsCompleted(),
                        ended.totalAttacks(),
                        ended.enemyDistrictsDestroyed()))
                .containsExactly(28_000, 2, 8, 9);
        assertThat(ended.offensiveReward()).isEqualTo(800);
        assertThat(ended.defensiveReward()).isEqualTo(300);
    }

    @Test
    void parseAll_leavesTheRewardsOfAnOngoingWeekendOpen() {
        var ongoing = fixture().getFirst();

        assertThat(ongoing.offensiveReward()).isNull();
        assertThat(ongoing.defensiveReward()).isNull();
    }

    @Test
    void parseAll_readsTheMembersWithTheirAttacksAndLoot() {
        assertThat(fixture().get(1).members())
                .containsExactly(
                        new RaidWeekend.Member(new Tag("#8YJ2Q"), "Leader Example", 6, 5, 1, 25_000),
                        new RaidWeekend.Member(new Tag("#9CUV"), "Co-Leader Example", 2, 5, 0, 3_000));
    }

    @Test
    void parseAll_ofAPlainArray_readsItsWeekends() {
        var json = JSON.readTree(Fixtures.read("capitalraidseasons.json"))
                .path("items")
                .toString();

        assertThat(parse(json)).hasSize(2);
    }

    @Test
    void parseAll_withoutWeekends_isEmpty() {
        assertThat(parse("{\"items\":[]}")).isEmpty();
        assertThat(parse("{}")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "\"state\": \"ended\"",
                "\"startTime\": \"20261204T070000.000Z\"",
                "\"endTime\": \"20261207T070000.000Z\"",
                "\"capitalTotalLoot\": 28000",
                "\"raidsCompleted\": 2",
                "\"totalAttacks\": 8",
                "\"enemyDistrictsDestroyed\": 9"
            })
    void weekendWithoutRequiredData_isSkipped(String field) {
        String json = Fixtures.read("capitalraidseasons.json").replace(field + ",", "");

        assertThat(parse(json)).extracting(RaidWeekend::ongoing).containsExactly(true);
    }

    @Test
    void weekendWithAnUnknownState_isSkipped() {
        String json = Fixtures.read("capitalraidseasons.json").replace("\"ended\"", "\"cancelled\"");

        assertThat(parse(json)).hasSize(1);
    }

    @Test
    void weekendEndingBeforeItStarts_isSkipped() {
        String json = Fixtures.read("capitalraidseasons.json")
                .replace("\"endTime\": \"20261207T070000.000Z\"", "\"endTime\": \"20261204T070000.000Z\"");

        assertThat(parse(json)).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "\"tag\": \"#9CUV\"",
                "\"name\": \"Co-Leader Example\"",
                "\"attacks\": 2",
                "\"capitalResourcesLooted\": 3000"
            })
    void memberWithoutRequiredData_isSkipped(String field) {
        String json = Fixtures.read("capitalraidseasons.json")
                .replace(field + ",", "")
                .replace(",\n          " + field + "\n", "\n");

        assertThat(parse(json).get(1).members())
                .extracting(RaidWeekend.Member::name)
                .containsExactly("Leader Example");
    }

    @Test
    void memberWithoutAttackLimit_isSkipped() {
        String json = Fixtures.read("capitalraidseasons.json")
                .replace("\"attacks\": 2,\n          \"attackLimit\": 5,", "\"attacks\": 2,");

        assertThat(parse(json).get(1).members())
                .extracting(RaidWeekend.Member::name)
                .containsExactly("Leader Example");
    }

    @Test
    void memberWithoutBonusAttackLimit_hasNoBonusAttacks() {
        String json = Fixtures.read("capitalraidseasons.json").replace("\"bonusAttackLimit\": 1,", "");

        assertThat(parse(json).get(1).members().getFirst().bonusAttackLimit()).isZero();
    }
}
