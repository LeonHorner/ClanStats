package app.clanstats.collector.jobs;

import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import app.clanstats.collector.CapitalRaidsSnapshotStored;
import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.CurrentWarSnapshotStored;
import app.clanstats.collector.LeagueGroupSnapshotStored;
import app.clanstats.collector.LeagueWarSnapshotStored;
import app.clanstats.collector.PlayerSnapshotStored;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.cocapi.CocApi;
import app.clanstats.collector.exclusions.ExcludedPlayerFilter;
import app.clanstats.collector.snapshots.SnapshotStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Set;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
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
    private final Supplier<? extends Collection<Tag>> trackedClans;
    private final Supplier<? extends Set<Tag>> excludedPlayers;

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
            CollectorMetrics metrics,
            Supplier<? extends Collection<Tag>> trackedClans,
            Supplier<? extends Set<Tag>> excludedPlayers) {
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
        this.trackedClans = trackedClans;
        this.excludedPlayers = excludedPlayers;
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
            case LEAGUE_GROUP -> api.leagueGroup(job.target());
            case LEAGUE_WAR -> api.leagueWar(job.target());
            case CAPITAL_RAIDS -> api.capitalRaids(job.target());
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

    private void completeSuccess(Job job, ApiResponse.Success response, Instant now) {
        JsonNode body;
        try {
            body = json.readTree(response.body());
        } catch (JacksonException e) {
            // Treated like a server error: the API is expected to answer with JSON.
            fail(job, new ApiResponse.ServerError(response.status()), "invalid JSON in response body", now);
            return;
        }
        ApiResponse.Success success = withoutExcludedPlayers(response, body);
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
            case LEAGUE_GROUP -> {
                queue.request(JobType.LEAGUE_WAR, ResponseParsing.leagueWarTags(body), now);
                events.publishEvent(
                        new LeagueGroupSnapshotStored(snapshotId, job.target(), success.fetchedAt(), success.body()));
                yield scheduling.nextLeagueGroupFetch(now, ResponseParsing.leagueGroupState(body), success.expiresAt());
            }
            case CAPITAL_RAIDS -> {
                events.publishEvent(
                        new CapitalRaidsSnapshotStored(snapshotId, job.target(), success.fetchedAt(), success.body()));
                yield scheduling.nextRaidFetch(now, ResponseParsing.raidStatus(body), success.expiresAt());
            }
            case LEAGUE_WAR -> {
                events.publishEvent(
                        new LeagueWarSnapshotStored(snapshotId, job.target(), success.fetchedAt(), success.body()));
                yield nextLeagueWarFetch(body, now, success.expiresAt());
            }
        };
        queue.reschedule(job, next);
    }

    /** Removes excluded players from the response before anything is stored or published. */
    private ApiResponse.Success withoutExcludedPlayers(ApiResponse.Success response, JsonNode body) {
        if (!ExcludedPlayerFilter.remove(body, excludedPlayers.get())) {
            return response;
        }
        return new ApiResponse.Success(
                response.status(), json.writeValueAsString(body), response.fetchedAt(), response.expiresAt());
    }

    /** A league war is followed until it ends, unless no tracked clan takes part in it. */
    private Instant nextLeagueWarFetch(JsonNode war, Instant now, @Nullable Instant expiresAt) {
        WarStatus status = ResponseParsing.warStatus(war);
        Set<Tag> tracked = Set.copyOf(trackedClans.get());
        boolean followed = status.state() != WarState.ENDED
                && ResponseParsing.warClanTags(war).stream().anyMatch(tracked::contains);
        return followed ? scheduling.nextWarFetch(now, status, expiresAt) : scheduling.afterLeagueWar(now);
    }

    private void fail(Job job, ApiResponse failure, String error, Instant now) {
        Instant next = retries.nextAttempt(failure, job.attempts() + 1, now);
        log.info("{} {} failed ({}); next attempt at {}", job.type(), job.target(), error, next);
        queue.retry(job, next, error);
    }
}
