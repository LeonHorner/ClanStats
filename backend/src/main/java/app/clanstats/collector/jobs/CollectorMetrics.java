package app.clanstats.collector.jobs;

import app.clanstats.coc.Tag;
import app.clanstats.collector.cocapi.ApiResponse;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Collector metrics: API responses by outcome ({@code clanstats.coc.api.responses}), queue depth
 * ({@code clanstats.collector.jobs.due}), how late jobs start ({@code clanstats.collector.job.lag}),
 * how long they take ({@code clanstats.collector.job.duration}) and when each tracked clan was last
 * collected ({@code clanstats.collector.clan.last.collected}).
 */
final class CollectorMetrics {

    private final MeterRegistry registry;
    private final Map<JobType, AtomicLong> due = new EnumMap<>(JobType.class);
    private final Map<Tag, AtomicLong> lastCollected = new ConcurrentHashMap<>();

    CollectorMetrics(MeterRegistry registry) {
        this.registry = registry;
        for (JobType type : JobType.values()) {
            AtomicLong value = new AtomicLong();
            due.put(type, value);
            Gauge.builder("clanstats.collector.jobs.due", value, AtomicLong::get)
                    .description("Pending jobs that are due")
                    .tag("type", type.value())
                    .register(registry);
        }
    }

    void response(JobType type, ApiResponse response) {
        Counter.builder("clanstats.coc.api.responses")
                .description("Clash of Clans API responses by outcome")
                .tag("type", type.value())
                .tag("outcome", response.getClass().getSimpleName())
                .register(registry)
                .increment();
    }

    void started(JobType type, Duration lag) {
        Timer.builder("clanstats.collector.job.lag")
                .description("Time between a job becoming due and a worker starting it")
                .tag("type", type.value())
                .register(registry)
                .record(lag.isNegative() ? Duration.ZERO : lag);
    }

    void finished(JobType type, Duration duration) {
        Timer.builder("clanstats.collector.job.duration")
                .description("Time a worker needed for a job, including waiting for the rate limit")
                .tag("type", type.value())
                .register(registry)
                .record(duration);
    }

    void dueJobs(Map<JobType, Long> counts) {
        due.forEach((type, value) -> value.set(counts.getOrDefault(type, 0L)));
    }

    /** When each tracked clan was last fetched successfully, so that monitoring sees collection fall behind. */
    void lastCollected(Map<Tag, Instant> clans) {
        clans.forEach((clan, at) ->
                lastCollected.computeIfAbsent(clan, this::registerLastCollected).set(at.getEpochSecond()));
    }

    private AtomicLong registerLastCollected(Tag clan) {
        AtomicLong value = new AtomicLong();
        Gauge.builder("clanstats.collector.clan.last.collected", value, AtomicLong::get)
                .description("Time of the latest successful fetch of a tracked clan")
                .baseUnit("seconds")
                .tag("clan", clan.value())
                .register(registry);
        return value;
    }
}
