package app.clanstats.donations.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.coc.Tag;
import app.clanstats.donations.internal.ClanMembers.Member;
import app.clanstats.donations.internal.DonationRules.Counters;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ClanMembersTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static JsonNode json(String body) {
        return JSON.readTree(body);
    }

    private static ClanMembers parse(String body) {
        return ClanMembers.parse(json(body)).orElseThrow();
    }

    private static String clanWith(String member) {
        return """
                {"tag":"#2PQ0LY","name":"Example Clan","memberList":[%s]}""".formatted(member);
    }

    @Test
    void fixture_readsEveryMemberWithTheirCounters() {
        var clan = parse(Fixtures.read("clan.json"));

        assertThat(clan.tag()).isEqualTo(new Tag("#2PQ0LY"));
        assertThat(clan.name()).isEqualTo("Example Clan");
        assertThat(clan.badgeUrl()).isEqualTo("https://example.test/badges/200/example.png");
        assertThat(clan.members())
                .containsExactly(
                        new Member(new Tag("#8YJ2Q"), "Leader Example", 16, new Counters(1_200, 300)),
                        new Member(new Tag("#9CUV"), "Co-Leader Example", 15, new Counters(800, 900)),
                        new Member(new Tag("#P2YLQ"), "Elder Example", 12, new Counters(0, 150)));
    }

    @Test
    void smallBadge_isUsedWithoutAMediumOne() {
        var clan = parse("""
                {"tag":"#2PQ0LY","name":"Example Clan","badgeUrls":{"small":"https://example.test/s.png"}}""");

        assertThat(clan.badgeUrl()).isEqualTo("https://example.test/s.png");
        assertThat(clan.members()).isEmpty();
    }

    @Test
    void clanWithoutTagOrName_isUnreadable() {
        assertThat(ClanMembers.parse(json("{\"name\":\"Example Clan\"}"))).isEmpty();
        assertThat(ClanMembers.parse(json("{\"tag\":\"#2PQ0LY\"}"))).isEmpty();
    }

    @Test
    void memberWithoutTownHall_isSkipped() {
        var clan = parse(clanWith("""
                {"tag":"#8YJ2Q","name":"Example","donations":5,"donationsReceived":0}"""));

        assertThat(clan.members()).isEmpty();
    }

    @Test
    void memberWithoutCounters_hasNone() {
        var clan = parse(clanWith("""
                {"tag":"#8YJ2Q","name":"Example","townHallLevel":15,"donations":5}"""));

        assertThat(clan.members()).singleElement().extracting(Member::counters).isNull();
    }

    @Test
    void memberWithNegativeCounters_hasNone() {
        var clan = parse(clanWith("""
                {"tag":"#8YJ2Q","name":"Example","townHallLevel":15,"donations":5,"donationsReceived":-1}"""));

        assertThat(clan.members()).singleElement().extracting(Member::counters).isNull();
    }

    @Test
    void memberWithNegativeDonations_hasNoCounters() {
        var clan = parse(clanWith("""
                {"tag":"#8YJ2Q","name":"Example","townHallLevel":15,"donations":-1,"donationsReceived":5}"""));

        assertThat(clan.members()).singleElement().extracting(Member::counters).isNull();
    }

    @Test
    void memberWithZeroCounters_hasThem() {
        var clan = parse(clanWith("""
                {"tag":"#8YJ2Q","name":"Example","townHallLevel":15,"donations":0,"donationsReceived":0}"""));

        assertThat(clan.members()).singleElement().extracting(Member::counters).isEqualTo(new Counters(0, 0));
    }
}
