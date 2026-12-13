package app.clanstats.collector.snapshots;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Retention of raw API snapshots ({@code clanstats.snapshots}).
 *
 * @param retentionMonths snapshots are kept at least this many months, then dropped with their partition
 * @param partitionsAhead monthly partitions created ahead of the current month
 */
@ConfigurationProperties("clanstats.snapshots")
record SnapshotProperties(int retentionMonths, int partitionsAhead) {}
