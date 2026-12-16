package app.clanstats.collector.exclusions;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.coc.Tag;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ExcludedPlayerFilterTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Tag EXCLUDED = new Tag("#P2Y");
    private static final Tag OTHER_EXCLUDED = new Tag("#QG8");

    private static JsonNode json(String value) {
        return JSON.readTree(value.replace('\'', '"'));
    }

    @Test
    void remove_dropsAnExcludedClanMember() {
        var clan = json("{'tag':'#2PQ0','memberList':[{'tag':'#P2Y','name':'Gone'},{'tag':'#P2YL','name':'Stays'}]}");

        boolean changed = ExcludedPlayerFilter.remove(clan, Set.of(EXCLUDED));

        assertThat(changed).isTrue();
        assertThat(clan).isEqualTo(json("{'tag':'#2PQ0','memberList':[{'tag':'#P2YL','name':'Stays'}]}"));
    }

    @Test
    void remove_withoutExcludedPlayers_changesNothing() {
        var clan = json("{'memberList':[{'tag':'#P2YL','name':'Stays'}]}");

        boolean changed = ExcludedPlayerFilter.remove(clan, Set.of(EXCLUDED));

        assertThat(changed).isFalse();
        assertThat(clan).isEqualTo(json("{'memberList':[{'tag':'#P2YL','name':'Stays'}]}"));
    }

    @Test
    void remove_withAnEmptyExclusionList_changesNothing() {
        var clan = json("{'memberList':[{'tag':'#P2Y','name':'Stays'}]}");

        assertThat(ExcludedPlayerFilter.remove(clan, Set.of())).isFalse();
        assertThat(clan).isEqualTo(json("{'memberList':[{'tag':'#P2Y','name':'Stays'}]}"));
    }

    @Test
    void remove_matchesWholeTagsOnly() {
        var clan = json("{'memberList':[{'tag':'#P2YQ'},{'tag':'#P'}]}");

        assertThat(ExcludedPlayerFilter.remove(clan, Set.of(EXCLUDED))).isFalse();
        assertThat(clan).isEqualTo(json("{'memberList':[{'tag':'#P2YQ'},{'tag':'#P'}]}"));
    }

    @Test
    void remove_dropsEveryExcludedPlayer() {
        var clan = json("{'memberList':[{'tag':'#QG8'},{'tag':'#P2YL'},{'tag':'#P2Y'}]}");

        ExcludedPlayerFilter.remove(clan, Set.of(EXCLUDED, OTHER_EXCLUDED));

        assertThat(clan).isEqualTo(json("{'memberList':[{'tag':'#P2YL'}]}"));
    }

    @Test
    void remove_dropsAnExcludedWarMemberWithTheirAttacks_andHidesThemAsTarget() {
        var war = json("""
                {'clan':{'tag':'#2PQ0','members':[
                  {'tag':'#P2YL','mapPosition':1,'attacks':[{'attackerTag':'#P2YL','defenderTag':'#P2Y','stars':2}],
                   'bestOpponentAttack':{'attackerTag':'#P2Y','defenderTag':'#P2YL','stars':1}}]},
                 'opponent':{'tag':'#9CUV','members':[
                  {'tag':'#P2Y','mapPosition':1,'attacks':[{'attackerTag':'#P2Y','defenderTag':'#P2YL','stars':1}]}]}}
                """);

        assertThat(ExcludedPlayerFilter.remove(war, Set.of(EXCLUDED))).isTrue();

        assertThat(war).isEqualTo(json("""
                {'clan':{'tag':'#2PQ0','members':[
                  {'tag':'#P2YL','mapPosition':1,'attacks':[{'attackerTag':'#P2YL','defenderTag':'#0','stars':2}],
                   'bestOpponentAttack':{'attackerTag':'#0','defenderTag':'#P2YL','stars':1}}]},
                 'opponent':{'tag':'#9CUV','members':[]}}
                """));
    }

    @Test
    void remove_dropsAnExcludedLeagueMember_butKeepsAClanWithTheSameTag() {
        var group = json("""
                {'clans':[{'tag':'#P2Y','members':[{'tag':'#P2YL'}]},{'tag':'#9CUV','members':[{'tag':'#P2Y'}]}]}
                """);

        ExcludedPlayerFilter.remove(group, Set.of(EXCLUDED));

        assertThat(group).isEqualTo(json("""
                {'clans':[{'tag':'#P2Y','members':[{'tag':'#P2YL'}]},{'tag':'#9CUV','members':[]}]}
                """));
    }

    @Test
    void remove_dropsAnExcludedRaider_andHidesThemAsAttacker() {
        var raids = json("""
                {'items':[{'members':[{'tag':'#P2Y','name':'Gone','attacks':6},{'tag':'#P2YL','name':'Stays'}],
                  'attackLog':[{'districts':[{'attacks':[
                    {'attacker':{'tag':'#P2Y','name':'Gone'},'stars':3},
                    {'attacker':{'tag':'#P2YL','name':'Stays'},'stars':1}]}]}]}]}
                """);

        assertThat(ExcludedPlayerFilter.remove(raids, Set.of(EXCLUDED))).isTrue();

        assertThat(raids).isEqualTo(json("""
                {'items':[{'members':[{'tag':'#P2YL','name':'Stays'}],
                  'attackLog':[{'districts':[{'attacks':[
                    {'attacker':{'tag':'#0'},'stars':3},
                    {'attacker':{'tag':'#P2YL','name':'Stays'},'stars':1}]}]}]}]}
                """));
    }

    @Test
    void remove_reportsAChangeWhenThePlayerIsOnlyATarget() {
        var war =
                json("{'clan':{'members':[{'tag':'#P2YL','attacks':[{'attackerTag':'#P2YL','defenderTag':'#P2Y'}]}]}}");

        assertThat(ExcludedPlayerFilter.remove(war, Set.of(EXCLUDED))).isTrue();
    }

    @Test
    void remove_reportsAChangeWhenThePlayerIsOnlyAnAttacker() {
        var raids = json("{'items':[{'defenseLog':[{'districts':[{'attacks':[{'attacker':{'tag':'#P2Y'}}]}]}]}]}");

        assertThat(ExcludedPlayerFilter.remove(raids, Set.of(EXCLUDED))).isTrue();
        assertThat(raids.toString()).doesNotContain("#P2Y");
    }
}
