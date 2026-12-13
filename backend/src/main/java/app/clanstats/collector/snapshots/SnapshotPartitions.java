package app.clanstats.collector.snapshots;

import java.time.Instant;
import java.time.YearMonth;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates upcoming and drops expired monthly partitions of {@code api_snapshots}. */
@Component
public class SnapshotPartitions {

    private static final Logger log = LoggerFactory.getLogger(SnapshotPartitions.class);

    private final DSLContext dsl;
    private final SnapshotProperties properties;

    SnapshotPartitions(DSLContext dsl, SnapshotProperties properties) {
        this.dsl = dsl;
        this.properties = properties;
    }

    /** Makes the partitions match the retention: creates missing ones and drops expired ones. */
    @Transactional
    public void ensure(Instant now) {
        var plan = PartitionPlan.of(now, properties.retentionMonths(), properties.partitionsAhead(), existing());
        for (YearMonth month : plan.toCreate()) {
            // Names and bounds are derived from YearMonth values, never from input.
            dsl.execute("create table if not exists " + PartitionPlan.name(month) + " partition of api_snapshots"
                    + " for values from ('" + PartitionPlan.lowerBound(month) + "') to ('"
                    + PartitionPlan.upperBound(month) + "')");
            log.info("Created snapshot partition {}", PartitionPlan.name(month));
        }
        for (YearMonth month : plan.toDrop()) {
            dsl.execute("drop table " + PartitionPlan.name(month));
            log.info(
                    "Dropped snapshot partition {} (older than {} months)",
                    PartitionPlan.name(month),
                    properties.retentionMonths());
        }
    }

    /** Months that have a partition. */
    Set<YearMonth> existing() {
        return dsl
                .fetch("select c.relname from pg_inherits i join pg_class c on c.oid = i.inhrelid"
                        + " where i.inhparent = 'api_snapshots'::regclass")
                .getValues(0, String.class)
                .stream()
                .map(PartitionPlan::month)
                .flatMap(Optional::stream)
                .collect(Collectors.toSet());
    }
}
