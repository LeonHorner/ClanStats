package app.clanstats.collector.jobs;

import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.CurrentWarSnapshotStored;
import app.clanstats.collector.PlayerSnapshotStored;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.cocapi.CocApi;
import app.clanstats.collector.snapshots.SnapshotStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionOperations;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs one job: fetches the target, then in one transaction stores the response as a raw snapshot,
 * publishes an event for the modules that process it and reschedules the job. Failures are
 * rescheduled according to the retry policy.
 */
final class JobProcessor {

    private static final Logger log = LoggerFactory.getLogger(JobProcessor.class);

    private final CocApi api;
    private final JobQueue queue;
    private final SnapshotStore snapshots;
    private final ApplicationEventPublisher events;
    private final SchedulingPolicy scheduling;
    private final RetryPolicy retries;
    private final Clock clock;
    private final JsonMapper json;
    private final TransactionOperations transactions;
    private final CollectorMetrics metrics;

    JobProcessor(
            CocApi api,
            JobQueue queue,
            SnapshotStore snapshots,
            ApplicationEventPublisher events,
            SchedulingPolicy scheduling,
            RetryPolicy retries,
            Clock clock,
            JsonMapper json,
            TransactionOperations transactions,
            CollectorMetrics metrics) {
        this.api = api;
        this.queue = queue;
        this.snapshots = snapshots;
        this.events = events;
        this.scheduling = scheduling;
        this.retries = retries;
        this.clock = clock;
        this.json = json;
        this.transactions = transactions;
        this.metrics = metrics;
    }

    void process(Job job) throws InterruptedException {
        Instant started = clock.instant();
        metrics.started(job.type(), Duration.between(job.dueAt(), started));
        ApiResponse response = fetch(job);
        metrics.response(job.type(), response);
        transactions.executeWithoutResult(status -> complete(job, response));
        metrics.finished(job.type(), Duration.between(started, clock.instant()));
    }

    private ApiResponse fetch(Job job) throws InterruptedException {
        return switch (job.type()) {
            case CLAN -> api.clan(job.target());
            case PLAYER -> api.player(job.target());
            case CURRENT_WAR -> api.currentWar(job.target());
        };
    }

    private void complete(Job job, ApiResponse response) {
        Instant now = clock.instant();
        switch (response) {
            case ApiResponse.Success success -> completeSuccess(job, success, now);
            case ApiResponse.NotFound notFound -> {
                snapshots.store(job.type().value(), job.target(), notFound);
                fail(job, response, response.toString(), now);
            }
            case ApiResponse.AccessDenied denied -> {
                snapshots.store(job.type().value(), job.target(), denied);
                fail(job, response, response.toString(), now);
            }
            default -> fail(job, response, response.toString(), now);
        }
    }

    private void completeSuccess(Job job, ApiResponse.Success success, Instant now) {
        JsonNode body;
        try {
            body = json.readTree(success.body());
        } catch (JacksonException e) {
            // Treated like a server error: the API is expected to answer with JSON.
            fail(job, new ApiResponse.ServerError(success.status()), "invalid JSON in response body", now);
            return;
        }
        long snapshotId = snapshots.store(job.type().value(), job.target(), success);
        Instant next = switch (job.type()) {
            case CLAN -> {
                queue.request(JobType.PLAYER, ResponseParsing.memberTags(body), now);
                events.publishEvent(
                        new ClanSnapshotStored(snapshotId, job.target(), success.fetchedAt(), success.body()));
                yield scheduling.nextClanFetch(now, success.expiresAt());
            }
            case PLAYER -> {
                events.publishEvent(
                        new PlayerSnapshotStored(snapshotId, job.target(), success.fetchedAt(), success.body()));
                yield scheduling.nextPlayerFetch(now, success.expiresAt());
            }
            case CURRENT_WAR -> {
                events.publishEvent(
                        new CurrentWarSnapshotStored(snapshotId, job.target(), success.fetchedAt(), success.body()));
                yield scheduling.nextWarFetch(now, ResponseParsing.warStatus(body), success.expiresAt());
            }
        };
        queue.reschedule(job, next);
    }

    private void fail(Job job, ApiResponse failure, String error, Instant now) {
        Instant next = retries.nextAttempt(failure, job.attempts() + 1, now);
        log.info("{} {} failed ({}); next attempt at {}", job.type(), job.target(), error, next);
        queue.retry(job, next, error);
    }
}
