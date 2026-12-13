package app.clanstats.clans.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.coc.Tag;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MembershipChangesTest {

    private static final Tag A = new Tag("#8YJ2Q");
    private static final Tag B = new Tag("#9CUV");
    private static final Tag C = new Tag("#P2YLQ");

    private static ClanResponse.Member member(Tag tag, Role role) {
        return new ClanResponse.Member(tag, "Example", role, 12);
    }

    @Test
    void newMembers_join() {
        var changes = MembershipChanges.between(Map.of(), List.of(member(A, Role.MEMBER)));

        assertThat(changes.joined()).containsExactly(member(A, Role.MEMBER));
        assertThat(changes.left()).isEmpty();
        assertThat(changes.roleChanged()).isEmpty();
    }

    @Test
    void missingMembers_leave() {
        var changes = MembershipChanges.between(Map.of(A, Role.MEMBER, B, Role.ELDER), List.of(member(A, Role.MEMBER)));

        assertThat(changes.left()).containsExactly(B);
        assertThat(changes.joined()).isEmpty();
    }

    @Test
    void membersWithAnotherRole_changeTheirRole() {
        var changes = MembershipChanges.between(Map.of(A, Role.MEMBER), List.of(member(A, Role.ELDER)));

        assertThat(changes.roleChanged()).containsExactly(member(A, Role.ELDER));
        assertThat(changes.joined()).isEmpty();
        assertThat(changes.left()).isEmpty();
    }

    @Test
    void unchangedMembers_produceNoChanges() {
        var changes = MembershipChanges.between(Map.of(A, Role.LEADER), List.of(member(A, Role.LEADER)));

        assertThat(changes.isEmpty()).isTrue();
    }

    @Test
    void anEmptyMemberList_letsEveryoneLeave() {
        var changes = MembershipChanges.between(Map.of(A, Role.MEMBER, C, Role.LEADER), List.of());

        assertThat(changes.left()).containsExactlyInAnyOrder(A, C);
        assertThat(changes.isEmpty()).isFalse();
    }
}
