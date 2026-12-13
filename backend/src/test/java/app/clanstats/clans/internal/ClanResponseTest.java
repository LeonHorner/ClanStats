package app.clanstats.clans.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.coc.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class ClanResponseTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void parse_readsClanAndMembers() {
        var clan = ClanResponse.parse(JSON.readTree(Fixtures.read("clan.json"))).orElseThrow();

        assertThat(clan.tag()).isEqualTo(new Tag("#2PQ0LY"));
        assertThat(clan.name()).isEqualTo("Example Clan");
        assertThat(clan.badgeUrl()).isEqualTo("https://example.test/badges/200/example.png");
        assertThat(clan.members())
                .containsExactly(
                        new ClanResponse.Member(new Tag("#8YJ2Q"), "Leader Example", Role.LEADER, 16),
                        new ClanResponse.Member(new Tag("#9CUV"), "Co-Leader Example", Role.CO_LEADER, 15),
                        new ClanResponse.Member(new Tag("#P2YLQ"), "Elder Example", Role.ELDER, 12));
    }

    @Test
    void parse_withoutMediumBadge_usesTheSmallOne() {
        var clan = ClanResponse.parse(JSON.readTree(Fixtures.read("clan-empty.json")))
                .orElseThrow();

        assertThat(clan.badgeUrl()).isEqualTo("https://example.test/badges/70/example.png");
        assertThat(clan.members()).isEmpty();
    }

    @Test
    void parse_skipsMembersWithMissingOrInvalidData() {
        var clan = ClanResponse.parse(JSON.readTree("""
                        {"tag":"#2PQ0LY","name":"Example Clan","memberList":[
                          {"tag":"#8YJ2Q","name":"Valid","role":"member","townHallLevel":10},
                          {"tag":"#9CUV","name":"No town hall","role":"member"},
                          {"tag":"#INVALID","name":"Bad tag","role":"member","townHallLevel":10},
                          {"name":"No tag","role":"member","townHallLevel":10},
                          {"tag":"#P2YLQ","role":"member","townHallLevel":10}
                        ]}
                        """)).orElseThrow();

        assertThat(clan.members()).extracting(ClanResponse.Member::tag).containsExactly(new Tag("#8YJ2Q"));
        assertThat(clan.badgeUrl()).isNull();
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {"{}", "{\"name\":\"No tag\"}", "{\"tag\":\"#2PQ0LY\"}", "{\"tag\":\"#BAD\",\"name\":\"Bad\"}"})
    void parse_withoutValidTagAndName_isEmpty(String body) {
        assertThat(ClanResponse.parse(JSON.readTree(body))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        "member, MEMBER",
        "MEMBER, MEMBER",
        "admin, ELDER",
        "ADMIN, ELDER",
        "coLeader, CO_LEADER",
        "COLEADER, CO_LEADER",
        "leader, LEADER",
        "LEADER, LEADER",
        "notMember, MEMBER",
        "somethingNew, MEMBER"
    })
    void role_acceptsObservedAndDocumentedSpellings(String value, Role expected) {
        assertThat(Role.parse(value)).isEqualTo(expected);
    }
}
