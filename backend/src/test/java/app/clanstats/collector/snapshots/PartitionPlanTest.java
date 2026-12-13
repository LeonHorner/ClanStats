package app.clanstats.collector.snapshots;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.YearMonth;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PartitionPlanTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");

    @Test
    void plan_createsTheCurrentAndUpcomingMonths() {
        var plan = PartitionPlan.of(NOW, 12, 2, Set.of());

        assertThat(plan.toCreate())
                .containsExactly(YearMonth.of(2026, 12), YearMonth.of(2027, 1), YearMonth.of(2027, 2));
        assertThat(plan.toDrop()).isEmpty();
    }

    @Test
    void plan_skipsExistingPartitions() {
        var plan = PartitionPlan.of(NOW, 12, 2, Set.of(YearMonth.of(2026, 12), YearMonth.of(2027, 1)));

        assertThat(plan.toCreate()).containsExactly(YearMonth.of(2027, 2));
    }

    @Test
    void plan_dropsPartitionsWhoseDataIsOlderThanTheRetention() {
        var existing = Set.of(YearMonth.of(2025, 10), YearMonth.of(2025, 11), YearMonth.of(2025, 12));

        var plan = PartitionPlan.of(NOW, 12, 2, existing);

        assertThat(plan.toDrop()).containsExactly(YearMonth.of(2025, 10), YearMonth.of(2025, 11));
    }

    @Test
    void plan_dropsAPartitionExactlyWhenItsLastDayLeavesTheRetention() {
        var existing = Set.of(YearMonth.of(2025, 11), YearMonth.of(2025, 12));

        var atCutoff = PartitionPlan.of(Instant.parse("2026-12-01T00:00:00Z"), 12, 2, existing);
        var justBefore = PartitionPlan.of(Instant.parse("2026-11-30T23:59:59Z"), 12, 2, existing);

        assertThat(atCutoff.toDrop()).containsExactly(YearMonth.of(2025, 11));
        assertThat(justBefore.toDrop()).isEmpty();
    }

    @Test
    void plan_neverDropsCurrentOrFuturePartitions() {
        var existing = Set.of(YearMonth.of(2026, 12), YearMonth.of(2027, 6));

        assertThat(PartitionPlan.of(NOW, 1, 0, existing).toDrop()).isEmpty();
    }

    @Test
    void name_usesYearAndMonth() {
        assertThat(PartitionPlan.name(YearMonth.of(2027, 1))).isEqualTo("api_snapshots_2027_01");
    }

    @Test
    void month_parsesPartitionNames() {
        assertThat(PartitionPlan.month("api_snapshots_2027_01")).contains(YearMonth.of(2027, 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"api_snapshots_default", "api_snapshots_2027_13", "api_snapshots_2027_1", "players"})
    void month_ignoresOtherTables(String table) {
        assertThat(PartitionPlan.month(table)).isEmpty();
    }
}
