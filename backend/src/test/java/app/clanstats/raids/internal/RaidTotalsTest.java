package app.clanstats.raids.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.coc.Tag;
import app.clanstats.raids.RaidQueries.MemberView;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RaidTotalsTest {

    private static final Tag LEADER = new Tag("#8YJ2Q");
    private static final Tag CO_LEADER = new Tag("#9CUV");
    private static final Tag ELDER = new Tag("#P2YLQ");

    private static Map<Tag, String> clan(Object... tagsAndNames) {
        Map<Tag, String> members = new LinkedHashMap<>();
        for (int i = 0; i < tagsAndNames.length; i += 2) {
            members.put((Tag) tagsAndNames[i], (String) tagsAndNames[i + 1]);
        }
        return members;
    }

    @Test
    void attackers_haveTheirLimitIncludingBonusAttacks() {
        var members = RaidTotals.members(
                List.of(
                        new RaidWeekend.Member(LEADER, "Leader Example", 4, 5, 1, 20_000),
                        new RaidWeekend.Member(CO_LEADER, "Co-Leader Example", 5, 5, 0, 9_000)),
                clan());

        assertThat(members)
                .containsExactly(
                        new MemberView(LEADER, "Leader Example", 4, 6, 2, 20_000),
                        new MemberView(CO_LEADER, "Co-Leader Example", 5, 5, 0, 9_000));
    }

    @Test
    void membersWhoDidNotAttack_haveTheBaseLimitOfTheAttackersUnused() {
        var members = RaidTotals.members(
                List.of(new RaidWeekend.Member(LEADER, "Leader Example", 6, 6, 1, 20_000)),
                clan(LEADER, "Leader Example", ELDER, "Elder Example"));

        assertThat(members)
                .containsExactly(
                        new MemberView(LEADER, "Leader Example", 6, 7, 1, 20_000),
                        new MemberView(ELDER, "Elder Example", 0, 6, 6, 0));
    }

    @Test
    void withoutAttackers_membersHaveTheDefaultLimitUnused() {
        assertThat(RaidTotals.members(List.of(), clan(ELDER, "Elder Example")))
                .containsExactly(new MemberView(ELDER, "Elder Example", 0, 5, 5, 0));
    }

    @Test
    void moreAttacksThanTheLimit_leaveNothingUnused() {
        assertThat(RaidTotals.members(List.of(new RaidWeekend.Member(LEADER, "Leader Example", 7, 5, 1, 1_000)), clan())
                        .getFirst()
                        .unusedAttacks())
                .isZero();
    }

    @Test
    void members_areOrderedByLootThenAttacksThenName() {
        var members = RaidTotals.members(
                List.of(
                        new RaidWeekend.Member(new Tag("#QQ"), "Zed", 5, 5, 0, 3_000),
                        new RaidWeekend.Member(new Tag("#RR"), "Bob", 6, 6, 0, 3_000),
                        new RaidWeekend.Member(new Tag("#GG"), "Amy", 5, 5, 0, 3_000),
                        new RaidWeekend.Member(new Tag("#YY"), "Cid", 1, 5, 0, 9_000)),
                clan(new Tag("#LL"), "Amy", new Tag("#CC"), "Amy"));

        assertThat(members)
                .extracting(member -> member.tag().value())
                .containsExactly("#YY", "#RR", "#GG", "#QQ", "#CC", "#LL");
    }

    @Test
    void unusedAttacks_sumAllMembers() {
        var members = List.of(
                new MemberView(LEADER, "Leader Example", 4, 6, 2, 0),
                new MemberView(ELDER, "Elder Example", 0, 5, 5, 0));

        assertThat(RaidTotals.unusedAttacks(members)).isEqualTo(7);
    }
}
