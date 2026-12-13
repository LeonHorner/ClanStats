package app.clanstats.schema;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import org.jooq.JSONB;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataAccessException;

class ApiSnapshotsSchemaIT extends SchemaTest {

    @Test
    void snapshots_arePartitionedByRangeOfFetchTime() {
        var strategy = dsl.fetchValue("""
                select p.partstrat::text || ':' || a.attname
                from pg_partitioned_table p
                join pg_attribute a on a.attrelid = p.partrelid and a.attnum = p.partattrs[0]
                where p.partrelid = 'api_snapshots'::regclass
                """);

        assertThat(strategy).isEqualTo("r:fetched_at");
    }

    @Test
    void snapshot_isStoredInThePartitionOfItsMonth() {
        createDecemberPartition();

        snapshot(T0, 200);

        assertThat(dsl.fetchCount(dsl.selectFrom("api_snapshots_2026_12"))).isOne();
    }

    @Test
    void snapshot_withoutAPartitionForItsMonth_isRejected() {
        createDecemberPartition();

        assertThatThrownBy(() -> snapshot(T0.plusMonths(1), 200))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("no partition");
    }

    @Test
    void snapshotPayload_isCompressedWithLz4() {
        var compression =
                dsl.fetchValue("select attcompression from pg_attribute where attrelid = 'api_snapshots'::regclass"
                        + " and attname = 'payload'");

        assertThat(compression).hasToString("l");
    }

    @ParameterizedTest
    @ValueSource(ints = {99, 600})
    void snapshot_withInvalidHttpStatus_isRejected(int status) {
        createDecemberPartition();

        assertRejectedBy("ck_api_snapshots_status_code", () -> snapshot(T0, status));
    }

    @ParameterizedTest
    @ValueSource(ints = {100, 599})
    void snapshot_withHttpStatusAtTheBounds_isAccepted(int status) {
        createDecemberPartition();

        assertAccepted(() -> snapshot(T0, status));
    }

    private void createDecemberPartition() {
        dsl.execute("""
                create table api_snapshots_2026_12 partition of api_snapshots
                for values from ('2026-12-01 00:00:00+00') to ('2027-01-01 00:00:00+00')
                """);
    }

    private void snapshot(OffsetDateTime fetchedAt, int status) {
        dsl.insertInto(API_SNAPSHOTS)
                .set(API_SNAPSHOTS.FETCHED_AT, fetchedAt)
                .set(API_SNAPSHOTS.RESOURCE, "player")
                .set(API_SNAPSHOTS.RESOURCE_TAG, "#2PQ0LY")
                .set(API_SNAPSHOTS.STATUS_CODE, status)
                .set(API_SNAPSHOTS.PAYLOAD, JSONB.valueOf("{\"tag\":\"#2PQ0LY\"}"))
                .execute();
    }
}
