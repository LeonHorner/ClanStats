package app.clanstats.collector.jobs;

import app.clanstats.coc.Tag;
import app.clanstats.collector.CollectionTargets;
import app.clanstats.collector.cocapi.CocApi;
import app.clanstats.collector.exclusions.PlayerExclusions;
import app.clanstats.collector.snapshots.SnapshotPartitions;
import app.clanstats.collector.snapshots.SnapshotStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Starts the collector when the application is ready: prepares snapshot partitions, registers the
 * jobs of the tracked clans and runs the workers. Without an API client (no API key configured) or
 * with zero workers, the workers do not start; {@link #runDueJobs()} then runs the due jobs on demand,
 * which tests use instead of waiting for background work.
 */
@Component
class Collector implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(Collector.class);

    /** How far back the latest fetch of a clan is looked up; older fetches leave the metric as it was. */
    private static final Duration LAST_COLLECTED_WINDOW = Duration.ofDays(2);

    private final ObjectProvider<CocApi> apis;
    private final ObjectProvider<CollectionTargets> targets;
    private final JobQueue queue;
    private final SnapshotPartitions partitions;
    private final SnapshotStore snapshots;
    private final ApplicationEventPublisher events;
    private final SchedulingPolicy scheduling;
    private final RetryPolicy retries;
    private final CollectorProperties properties;
    private final CollectorMetrics metrics;
    private final Clock clock;
    private final JsonMapper json;
    private final TransactionTemplate transactions;
    private final PlayerExclusions exclusions;
    private final List<Thread> workers = new ArrayList<>();
    private volatile boolean running;
    private @Nullable JobProcessor processor;

    Collector(
            ObjectProvider<CocApi> apis,
            ObjectProvider<CollectionTargets> targets,
            JobQueue queue,
            SnapshotPartitions partitions,
            SnapshotStore snapshots,
            ApplicationEventPublisher events,
            SchedulingPolicy scheduling,
            RetryPolicy retries,
            CollectorProperties properties,
            CollectorMetrics metrics,
            Clock clock,
            JsonMapper json,
            TransactionTemplate transactions,
            PlayerExclusions exclusions) {
        this.apis = apis;
        this.targets = targets;
        this.queue = queue;
        this.partitions = partitions;
        this.snapshots = snapshots;
        this.events = events;
        this.scheduling = scheduling;
        this.retries = retries;
        this.properties = properties;
        this.metrics = metrics;
        this.clock = clock;
        this.json = json;
        this.transactions = transactions;
        this.exclusions = exclusions;
    }

    @EventListener(ApplicationReadyEvent.class)
    void start() {
        partitions.ensure(clock.instant());
        registerTrackedClans();
        JobProcessor processor = processor();
        if (processor == null) {
            log.warn("No Clash of Clans API key configured (CLANSTATS_COC_API_KEYS); data collection is disabled");
            return;
        }
        if (properties.workers() == 0) {
            log.warn("No collector workers configured; jobs run only on demand");
            return;
        }
        running = true;
        for (int i = 1; i <= properties.workers(); i++) {
            workers.add(Thread.ofVirtual().name("collector-" + i).start(() -> work(processor)));
        }
        log.info("Collector started with {} workers", properties.workers());
    }

    private synchronized @Nullable JobProcessor processor() {
        if (processor == null) {
            CocApi api = apis.getIfAvailable();
            if (api != null) {
                processor = new JobProcessor(
                        api,
                        queue,
                        snapshots,
                        events,
                        scheduling,
                        retries,
                        clock,
                        json,
                        transactions,
                        metrics,
                        this::activeClans,
                        exclusions::tags);
            }
        }
        return processor;
    }

    /**
     * Runs the jobs that are due now, one after the other in the calling thread, including jobs that
     * become due while they run, and returns how many ran.
     *
     * @throws IllegalStateException without an API client
     */
    int runDueJobs() throws InterruptedException {
        JobProcessor processor = processor();
        if (processor == null) {
            throw new IllegalStateException("No Clash of Clans API client");
        }
        int count = 0;
        List<Job> jobs = queue.claim(1, clock.instant(), properties.lease());
        while (!jobs.isEmpty()) {
            run(processor, jobs.getFirst());
            count++;
            jobs = queue.claim(1, clock.instant(), properties.lease());
        }
        return count;
    }

    private List<Tag> activeClans() {
        return targets.orderedStream()
                .flatMap(target -> target.activeClans().stream())
                .distinct()
                .toList();
    }

    /** Creates the jobs of the active tracked clans and removes those of clans no longer tracked. */
    void registerTrackedClans() {
        List<Tag> clans = activeClans();
        Instant now = clock.instant();
        transactions.executeWithoutResult(status -> {
            for (JobType type :
                    List.of(JobType.CLAN, JobType.CURRENT_WAR, JobType.LEAGUE_GROUP, JobType.CAPITAL_RAIDS)) {
                queue.request(type, clans, now);
                queue.removeAllExcept(type, clans);
            }
        });
        log.info("Collecting {} tracked clans", clans.size());
    }

    private void work(JobProcessor processor) {
        while (running) {
            try {
                List<Job> jobs = queue.claim(1, clock.instant(), properties.lease());
                if (jobs.isEmpty()) {
                    Thread.sleep(properties.idlePollInterval());
                } else {
                    run(processor, jobs.getFirst());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException e) {
                log.error("Collector worker failed; continuing", e);
                sleepQuietly();
            }
        }
    }

    private void run(JobProcessor processor, Job job) throws InterruptedException {
        MDC.put("job", job.type().value() + " " + job.target());
        try {
            processor.process(job);
        } catch (RuntimeException e) {
            log.error("Job failed", e);
            queue.retry(
                    job,
                    clock.instant().plus(properties.retryBase()),
                    e.getClass().getSimpleName());
        } finally {
            MDC.remove("job");
        }
    }

    private void sleepQuietly() {
        try {
            Thread.sleep(properties.idlePollInterval());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Daily: keeps snapshot partitions in line with the retention and removes orphaned player and
     * league war jobs.
     */
    @Scheduled(cron = "${clanstats.collector.maintenance-cron}", zone = "UTC")
    void maintain() {
        Instant now = clock.instant();
        partitions.ensure(now);
        int expired = queue.expire(JobType.PLAYER, now.minus(properties.playerJobExpiry()));
        log.info("Removed {} player jobs no longer requested by a tracked clan", expired);
        int expiredWars = queue.expire(JobType.LEAGUE_WAR, now.minus(properties.playerJobExpiry()));
        log.info("Removed {} league war jobs no longer listed in a league group", expiredWars);
    }

    @Scheduled(fixedDelayString = "PT30S")
    void refreshMetrics() {
        Instant now = clock.instant();
        metrics.dueJobs(queue.dueCounts(now));
        metrics.lastCollected(
                snapshots.latestSuccess(JobType.CLAN.value(), activeClans(), now.minus(LAST_COLLECTED_WINDOW)));
    }

    @Override
    public void destroy() throws InterruptedException {
        running = false;
        for (Thread worker : workers) {
            worker.interrupt();
        }
        for (Thread worker : workers) {
            worker.join(properties.lease());
        }
    }
}
