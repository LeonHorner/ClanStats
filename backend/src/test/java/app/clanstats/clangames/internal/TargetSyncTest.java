package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.clangames.internal.ClanGamesTargets.TownHallPoints;
import app.clanstats.clangames.internal.TargetSync.StoredTarget;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class TargetSyncTest {

    private static final Instant NOW = Instant.parse("2027-01-01T00:00:00Z");
    private static final Instant VALID_FROM = Instant.parse("2027-01-22T08:00:00Z");
    private static final Tag CLAN = new Tag("#2PQ0LY");

    private static Target target(int points) {
        return new Target(null, VALID_FROM, points, List.of(new TownHallPoints(12, points * 2)));
    }

    @Test
    void plan_addsConfiguredTargetsThatAreNotStored() {
        var configured = target(1_000);

        var plan = TargetSync.plan(List.of(configured), List.of(), NOW);

        assertThat(plan.toAdd()).containsExactly(configured);
        assertThat(plan.toUpdate()).isEmpty();
        assertThat(plan.conflicts()).isEmpty();
    }

    @Test
    void plan_matchesTargetsByClanAndValidFrom() {
        var stored = new StoredTarget(3, target(1_000));
        var clanTarget = new Target(CLAN, VALID_FROM, 1_000, List.of());

        var plan = TargetSync.plan(List.of(clanTarget), List.of(stored), NOW);

        assertThat(plan.toAdd()).containsExactly(clanTarget);
    }

    @Test
    void plan_updatesTargetsThatAreNotValidYet() {
        var stored = new StoredTarget(3, target(1_000));

        var plan = TargetSync.plan(List.of(target(1_500)), List.of(stored), NOW);

        assertThat(plan.toUpdate()).containsExactly(new StoredTarget(3, target(1_500)));
        assertThat(plan.toAdd()).isEmpty();
    }

    @Test
    void plan_neverChangesATargetThatIsValid() {
        var stored = new StoredTarget(3, target(1_000));
        var configured = target(1_500);

        var plan = TargetSync.plan(List.of(configured), List.of(stored), VALID_FROM);

        assertThat(plan.toUpdate()).isEmpty();
        assertThat(plan.conflicts()).containsExactly(configured);
    }

    @Test
    void plan_leavesUnchangedTargetsAlone() {
        var plan = TargetSync.plan(List.of(target(1_000)), List.of(new StoredTarget(3, target(1_000))), VALID_FROM);

        assertThat(plan.toAdd()).isEmpty();
        assertThat(plan.toUpdate()).isEmpty();
        assertThat(plan.conflicts()).isEmpty();
    }
}
