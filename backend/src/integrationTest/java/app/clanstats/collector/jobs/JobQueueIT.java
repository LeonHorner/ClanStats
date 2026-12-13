package app.clanstats.collector.jobs;

import static app.clanstats.jooq.Tables.COLLECTOR_JOBS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import app.clanstats.TestcontainersConfiguration;
import app.clanstats.coc.Tag;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jooq.test.autoconfigure.JooqTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Runs without a test transaction so that claims commit like in production; cleans up itself. */
@JooqTest
@Import({TestcontainersConfiguration.class, JobQueue.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JobQueueIT {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private static final Duration LEASE = Duration.ofMinutes(10);
    private static final Tag A = new Tag("#2PQ0LY");
    private static final Tag B = new Tag("#8YJ2Q");
    private static final Tag C = new Tag("#9CUV");

    @Autowired
    private JobQueue queue;

    @Autowired
    private DSLContext dsl;

    @BeforeEach
    void emptyQueue() {
        dsl.deleteFrom(COLLECTOR_JOBS).execute();
    }

    @Test
    void request_createsJobsDueImmediately() {
        queue.request(JobType.PLAYER, List.of(A, B), NOW);

        assertThat(queue.claim(10, NOW, LEASE))
                .extracting(Job::target, Job::dueAt, Job::attempts)
                .containsExactlyInAnyOrder(tuple(A, NOW, 0), tuple(B, NOW, 0));
    }

    @Test
    void request_forAnExistingJob_keepsItsDueTime() {
        queue.request(JobType.PLAYER, List.of(A), NOW);
        queue.reschedule(queue.claim(1, NOW, LEASE).getFirst(), NOW.plusSeconds(3600));

        queue.request(JobType.PLAYER, List.of(A), NOW.plusSeconds(60));

        assertThat(queue.claim(10, NOW.plusSeconds(60), LEASE)).isEmpty();
        assertThat(queue.claim(10, NOW.plusSeconds(3600), LEASE)).hasSize(1);
    }

    @Test
    void claim_returnsOnlyDueJobs_highestPriorityFirst() {
        queue.request(JobType.PLAYER, List.of(A), NOW.minusSeconds(60));
        queue.request(JobType.CURRENT_WAR, List.of(B), NOW);
        queue.request(JobType.CLAN, List.of(C), NOW.plusSeconds(1));

        assertThat(queue.claim(10, NOW, LEASE))
                .extracting(Job::type)
                .containsExactly(JobType.CURRENT_WAR, JobType.PLAYER);
    }

    @Test
    void claim_withinTheSamePriority_takesTheLongestDueFirst() {
        queue.request(JobType.PLAYER, List.of(A), NOW);
        queue.request(JobType.PLAYER, List.of(B), NOW.minusSeconds(60));

        assertThat(queue.claim(1, NOW, LEASE)).extracting(Job::target).containsExactly(B);
    }

    @Test
    void claimedJob_isNotClaimedAgainWithinTheLease() {
        queue.request(JobType.PLAYER, List.of(A), NOW);
        queue.claim(10, NOW, LEASE);

        assertThat(queue.claim(10, NOW.plus(LEASE).minusSeconds(1), LEASE)).isEmpty();
    }

    @Test
    void claimedJob_isClaimedAgainAfterTheLease() {
        queue.request(JobType.PLAYER, List.of(A), NOW);
        queue.claim(10, NOW, LEASE);

        assertThat(queue.claim(10, NOW.plus(LEASE), LEASE))
                .extracting(Job::target)
                .containsExactly(A);
    }

    @Test
    void concurrentClaims_neverReturnTheSameJob() throws Exception {
        List<Tag> targets = IntStream.range(0, 200).mapToObj(TestTags::of).toList();
        queue.request(JobType.PLAYER, targets, NOW);

        List<Callable<List<Job>>> workers = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            workers.add(() -> {
                List<Job> claimed = new ArrayList<>();
                List<Job> batch = queue.claim(5, NOW, LEASE);
                while (!batch.isEmpty()) {
                    claimed.addAll(batch);
                    batch = queue.claim(5, NOW, LEASE);
                }
                return claimed;
            });
        }
        List<Long> claimedIds = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (var result : executor.invokeAll(workers)) {
                result.get().forEach(job -> claimedIds.add(job.id()));
            }
        }

        assertThat(claimedIds).hasSize(200).doesNotHaveDuplicates();
    }

    @Test
    void reschedule_makesTheJobDueAtTheNextTimeAndResetsAttempts() {
        queue.request(JobType.PLAYER, List.of(A), NOW);
        queue.retry(queue.claim(1, NOW, LEASE).getFirst(), NOW, "timeout");
        var job = queue.claim(1, NOW, LEASE).getFirst();

        boolean rescheduled = queue.reschedule(job, NOW.plusSeconds(600));

        assertThat(rescheduled).isTrue();
        assertThat(queue.claim(1, NOW.plusSeconds(599), LEASE)).isEmpty();
        assertThat(queue.claim(1, NOW.plusSeconds(600), LEASE))
                .extracting(Job::attempts)
                .containsExactly(0);
    }

    @Test
    void retry_countsTheAttemptAndKeepsTheError() {
        queue.request(JobType.PLAYER, List.of(A), NOW);

        queue.retry(queue.claim(1, NOW, LEASE).getFirst(), NOW.plusSeconds(60), "Timeout[]");

        var row = dsl.selectFrom(COLLECTOR_JOBS).fetchSingle();
        assertThat(row.getAttempts()).isEqualTo(1);
        assertThat(row.getLastError()).isEqualTo("Timeout[]");
        assertThat(row.getState()).isEqualTo("pending");
        assertThat(row.getDueAt()).isEqualTo(NOW.plusSeconds(60).atOffset(ZoneOffset.UTC));
    }

    @Test
    void completion_afterTheJobWasClaimedAgain_isIgnored() {
        queue.request(JobType.PLAYER, List.of(A), NOW);
        var expired = queue.claim(1, NOW, LEASE).getFirst();
        queue.claim(1, NOW.plus(LEASE), LEASE);

        assertThat(queue.reschedule(expired, NOW.plusSeconds(3600))).isFalse();
        assertThat(queue.retry(expired, NOW.plusSeconds(3600), "late")).isFalse();
    }

    @Test
    void removeAllExcept_deletesJobsOfOtherTargetsOfThatType() {
        queue.request(JobType.CLAN, List.of(A, B), NOW);
        queue.request(JobType.PLAYER, List.of(C), NOW);

        int removed = queue.removeAllExcept(JobType.CLAN, List.of(A));

        assertThat(removed).isOne();
        assertThat(queue.claim(10, NOW, LEASE))
                .extracting(Job::type, Job::target)
                .containsExactlyInAnyOrder(tuple(JobType.CLAN, A), tuple(JobType.PLAYER, C));
    }

    @Test
    void expire_deletesPendingJobsNotRequestedSinceTheCutoff() {
        queue.request(JobType.PLAYER, List.of(A), NOW.minusSeconds(120));
        queue.request(JobType.PLAYER, List.of(B), NOW.minusSeconds(60));

        int expired = queue.expire(JobType.PLAYER, NOW.minusSeconds(60));

        assertThat(expired).isOne();
        assertThat(queue.claim(10, NOW, LEASE)).extracting(Job::target).containsExactly(B);
    }

    @Test
    void dueCounts_countPendingDueJobsPerType() {
        queue.request(JobType.PLAYER, List.of(A, B), NOW);
        queue.request(JobType.CLAN, List.of(C), NOW.plusSeconds(1));

        assertThat(queue.dueCounts(NOW))
                .containsEntry(JobType.PLAYER, 2L)
                .containsEntry(JobType.CLAN, 0L)
                .containsEntry(JobType.CURRENT_WAR, 0L);
    }
}
