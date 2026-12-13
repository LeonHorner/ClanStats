package app.clanstats.collector.snapshots;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Monthly partitions of {@code api_snapshots} to create and to drop. A partition is dropped once all
 * of its rows are older than the retention period, that is when its exclusive upper bound is at
 * least {@code retentionMonths} in the past.
 */
record PartitionPlan(List<YearMonth> toCreate, List<YearMonth> toDrop) {

    private static final String PREFIX = "api_snapshots_";
    private static final Pattern NAME = Pattern.compile("api_snapshots_(\\d{4})_(0[1-9]|1[0-2])");

    static PartitionPlan of(Instant now, int retentionMonths, int monthsAhead, Set<YearMonth> existing) {
        var utcNow = now.atOffset(ZoneOffset.UTC);
        YearMonth current = YearMonth.from(utcNow);
        Instant cutoff = utcNow.minusMonths(retentionMonths).toInstant();
        List<YearMonth> toCreate = Stream.iterate(current, month -> month.plusMonths(1))
                .limit(monthsAhead + 1L)
                .filter(month -> !existing.contains(month))
                .toList();
        List<YearMonth> toDrop = existing.stream()
                .filter(month -> !upperBound(month).isAfter(cutoff))
                .sorted()
                .toList();
        return new PartitionPlan(toCreate, toDrop);
    }

    static Instant lowerBound(YearMonth month) {
        return month.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    static Instant upperBound(YearMonth month) {
        return lowerBound(month.plusMonths(1));
    }

    static String name(YearMonth month) {
        return PREFIX + String.format("%04d_%02d", month.getYear(), month.getMonthValue());
    }

    static Optional<YearMonth> month(String table) {
        var matcher = NAME.matcher(table);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(YearMonth.of(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))));
    }
}
