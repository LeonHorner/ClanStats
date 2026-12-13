package app.clanstats.clans.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.clanstats.clans.internal.TrackedClanSync.Status;
import app.clanstats.clans.internal.TrackedClanSync.TrackedClan;
import app.clanstats.coc.Tag;
import java.util.List;
import org.junit.jupiter.api.Test;

class TrackedClanSyncTest {

    private static final Tag A = new Tag("#2PQ0LY");
    private static final Tag B = new Tag("#8YJ2Q");
    private static final Tag C = new Tag("#9CUV");

    @Test
    void plan_addsConfiguredClansThatAreNotStored() {
        var plan = TrackedClanSync.plan(List.of(A, B), List.of());

        assertThat(plan).isEqualTo(new TrackedClanSync.Plan(List.of(A, B), List.of(), List.of()));
    }

    @Test
    void plan_reactivatesConfiguredInactiveClans() {
        var plan = TrackedClanSync.plan(List.of(A), List.of(new TrackedClan(A, Status.INACTIVE)));

        assertThat(plan).isEqualTo(new TrackedClanSync.Plan(List.of(), List.of(A), List.of()));
    }

    @Test
    void plan_deactivatesActiveClansThatAreNoLongerConfigured() {
        var plan = TrackedClanSync.plan(List.of(), List.of(new TrackedClan(A, Status.ACTIVE)));

        assertThat(plan).isEqualTo(new TrackedClanSync.Plan(List.of(), List.of(), List.of(A)));
    }

    @Test
    void plan_leavesMatchingClansUnchanged() {
        var existing = List.of(new TrackedClan(A, Status.ACTIVE), new TrackedClan(B, Status.INACTIVE));

        assertThat(TrackedClanSync.plan(List.of(A), existing))
                .isEqualTo(new TrackedClanSync.Plan(List.of(), List.of(), List.of()));
    }

    @Test
    void plan_combinesAllChanges() {
        var existing = List.of(new TrackedClan(A, Status.ACTIVE), new TrackedClan(B, Status.INACTIVE));

        assertThat(TrackedClanSync.plan(List.of(B, C), existing))
                .isEqualTo(new TrackedClanSync.Plan(List.of(C), List.of(B), List.of(A)));
    }

    @Test
    void configuredTags_areNormalizedAndDeduplicated() {
        assertThat(TrackedClanSync.configuredTags(List.of(" 2pq0ly", "#2PQ0LY", "8YJ2Q", "")))
                .containsExactly(A, B);
    }

    @Test
    void configuredTags_withAnInvalidEntry_failNamingTheEntry() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TrackedClanSync.configuredTags(List.of("#2PQ0LY", "#INVALID")))
                .withMessageContaining("CLANSTATS_TRACKED_CLANS")
                .withMessageContaining("#INVALID");
    }
}
