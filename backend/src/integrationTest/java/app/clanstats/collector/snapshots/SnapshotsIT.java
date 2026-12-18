package app.clanstats.collector.snapshots;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;
import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.coc.Tag;
import app.clanstats.collector.cocapi.ApiResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jooq.test.autoconfigure.JooqTest;
import org.springframework.context.annotation.Import;

@JooqTest(properties = {"clanstats.snapshots.retention-months=12", "clanstats.snapshots.partitions-ahead=2"})
@Import({IntegrationTestConfiguration.class, SnapshotPartitions.class, SnapshotStore.class, SnapshotConfiguration.class
})
class SnapshotsIT {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private static final Tag TAG = new Tag("#2PQ0LY");

    @Autowired
    private SnapshotPartitions partitions;

    @Autowired
    private SnapshotStore store;

    @Autowired
    private DSLContext dsl;

    @Test
    void ensure_createsTheCurrentAndUpcomingMonthlyPartitions() {
        partitions.ensure(NOW);

        assertThat(partitions.existing())
                .containsExactlyInAnyOrder(YearMonth.of(2026, 12), YearMonth.of(2027, 1), YearMonth.of(2027, 2));
    }

    @Test
    void ensure_isIdempotent() {
        partitions.ensure(NOW);
        partitions.ensure(NOW);

        assertThat(partitions.existing()).hasSize(3);
    }

    @Test
    void ensure_dropsPartitionsOlderThanTheRetentionWithTheirRows() {
        partitions.ensure(NOW.minus(Duration.ofDays(400)));
        store.store("player", TAG, new ApiResponse.Success(200, "{}", NOW.minus(Duration.ofDays(400)), null));

        partitions.ensure(NOW);

        assertThat(partitions.existing()).doesNotContain(YearMonth.of(2025, 11)).contains(YearMonth.of(2026, 12));
        assertThat(dsl.fetchCount(API_SNAPSHOTS)).isZero();
    }

    @Test
    void store_keepsTheBodyOfASuccessfulResponse() {
        partitions.ensure(NOW);

        long id = store.store("player", TAG, new ApiResponse.Success(200, "{\"tag\":\"#2PQ0LY\"}", NOW, null));

        var row = dsl.selectFrom(API_SNAPSHOTS).where(API_SNAPSHOTS.ID.eq(id)).fetchSingle();
        assertThat(row.getResource()).isEqualTo("player");
        assertThat(row.getResourceTag()).isEqualTo("#2PQ0LY");
        assertThat(row.getStatusCode()).isEqualTo(200);
        assertThat(row.getFetchedAt().toInstant()).isEqualTo(NOW);
        assertThat(row.getPayload()).isEqualTo(JSONB.valueOf("{\"tag\":\"#2PQ0LY\"}"));
    }

    @Test
    void store_keepsTheStatusOfAFailedResponseWithoutPayload() {
        partitions.ensure(NOW);

        long id = store.store("player", TAG, new ApiResponse.NotFound(NOW));

        var row = dsl.selectFrom(API_SNAPSHOTS).where(API_SNAPSHOTS.ID.eq(id)).fetchSingle();
        assertThat(row.getStatusCode()).isEqualTo(404);
        assertThat(row.getPayload()).isNull();
    }

    @Test
    void oldestFetchedAt_isTheEarliestStoredResponseOfAnyKind() {
        partitions.ensure(NOW.minus(Duration.ofDays(40)));
        store.store("clan", TAG, new ApiResponse.Success(200, "{}", NOW, null));
        store.store("player", TAG, new ApiResponse.NotFound(NOW.minus(Duration.ofDays(40))));
        store.store("player", TAG, new ApiResponse.Success(200, "{}", NOW.minus(Duration.ofDays(3)), null));

        assertThat(store.oldestFetchedAt()).contains(NOW.minus(Duration.ofDays(40)));
    }

    @Test
    void oldestFetchedAt_withoutSnapshots_isEmpty() {
        partitions.ensure(NOW);

        assertThat(store.oldestFetchedAt()).isEqualTo(Optional.empty());
    }
}
