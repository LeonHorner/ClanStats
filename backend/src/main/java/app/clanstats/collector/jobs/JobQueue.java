package app.clanstats.collector.jobs;

import static app.clanstats.jooq.Tables.COLLECTOR_JOBS;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.select;

import app.clanstats.coc.Tag;
import app.clanstats.jooq.tables.records.CollectorJobsRecord;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/**
 * The persistent job queue in {@code collector_jobs}: one recurring job per type and target.
 * Workers claim due jobs with {@code FOR UPDATE SKIP LOCKED}, so concurrent workers never get the
 * same job; a claimed job that is not completed within the lease is claimed again.
 */
@Component
class JobQueue {

    private static final String PENDING = "pending";
    private static final String RUNNING = "running";

    private final DSLContext dsl;

    JobQueue(DSLContext dsl) {
        this.dsl = dsl;
    }

    /** Claims up to {@code limit} due jobs, highest priority and longest due first. */
    List<Job> claim(int limit, Instant now, Duration lease) {
        var claimable = select(COLLECTOR_JOBS.ID)
                .from(COLLECTOR_JOBS)
                .where(COLLECTOR_JOBS.STATE.eq(PENDING).and(COLLECTOR_JOBS.DUE_AT.le(utc(now))))
                .or(COLLECTOR_JOBS.STATE.eq(RUNNING).and(COLLECTOR_JOBS.CLAIMED_AT.le(utc(now.minus(lease)))))
                .orderBy(COLLECTOR_JOBS.PRIORITY.desc(), COLLECTOR_JOBS.DUE_AT)
                .limit(limit)
                .forUpdate()
                .skipLocked();
        return dsl
                .update(COLLECTOR_JOBS)
                .set(COLLECTOR_JOBS.STATE, RUNNING)
                .set(COLLECTOR_JOBS.CLAIMED_AT, utc(now))
                .where(COLLECTOR_JOBS.ID.in(claimable))
                .returning()
                .fetch()
                .stream()
                .sorted(JobQueue::compareClaimOrder)
                .map(JobQueue::toJob)
                .toList();
    }

    /** Completes a successful run: the job becomes due again at {@code nextDue}. */
    boolean reschedule(Job job, Instant nextDue) {
        return dsl.update(COLLECTOR_JOBS)
                        .set(COLLECTOR_JOBS.STATE, PENDING)
                        .setNull(COLLECTOR_JOBS.CLAIMED_AT)
                        .set(COLLECTOR_JOBS.DUE_AT, utc(nextDue))
                        .set(COLLECTOR_JOBS.ATTEMPTS, 0)
                        .setNull(COLLECTOR_JOBS.LAST_ERROR)
                        .where(stillClaimed(job))
                        .execute()
                == 1;
    }

    /** Completes a failed run: counts the attempt and retries at {@code nextAttempt}. */
    boolean retry(Job job, Instant nextAttempt, String error) {
        return dsl.update(COLLECTOR_JOBS)
                        .set(COLLECTOR_JOBS.STATE, PENDING)
                        .setNull(COLLECTOR_JOBS.CLAIMED_AT)
                        .set(COLLECTOR_JOBS.DUE_AT, utc(nextAttempt))
                        .set(COLLECTOR_JOBS.ATTEMPTS, COLLECTOR_JOBS.ATTEMPTS.plus(1))
                        .set(COLLECTOR_JOBS.LAST_ERROR, error)
                        .where(stillClaimed(job))
                        .execute()
                == 1;
    }

    /**
     * Registers that the targets need to be fetched: creates missing jobs due {@code now} and marks
     * existing ones as requested without changing their schedule.
     */
    void request(JobType type, Collection<Tag> targets, Instant now) {
        if (targets.isEmpty()) {
            return;
        }
        var insert = dsl.insertInto(
                COLLECTOR_JOBS,
                COLLECTOR_JOBS.TYPE,
                COLLECTOR_JOBS.TARGET,
                COLLECTOR_JOBS.PRIORITY,
                COLLECTOR_JOBS.DUE_AT,
                COLLECTOR_JOBS.LAST_REQUESTED_AT);
        for (Tag target : targets) {
            insert = insert.values(type.value(), target.value(), type.priority(), utc(now), utc(now));
        }
        insert.onConflict(COLLECTOR_JOBS.TYPE, COLLECTOR_JOBS.TARGET)
                .doUpdate()
                .set(COLLECTOR_JOBS.LAST_REQUESTED_AT, utc(now))
                .execute();
    }

    /** Deletes the jobs of a type whose target is not in {@code keep}. */
    int removeAllExcept(JobType type, Collection<Tag> keep) {
        return dsl.deleteFrom(COLLECTOR_JOBS)
                .where(COLLECTOR_JOBS.TYPE.eq(type.value()))
                .and(COLLECTOR_JOBS.TARGET.notIn(keep.stream().map(Tag::value).toList()))
                .execute();
    }

    /** Deletes pending jobs of a type that nobody requested since {@code requestedBefore}. */
    int expire(JobType type, Instant requestedBefore) {
        return dsl.deleteFrom(COLLECTOR_JOBS)
                .where(COLLECTOR_JOBS.TYPE.eq(type.value()))
                .and(COLLECTOR_JOBS.STATE.eq(PENDING))
                .and(COLLECTOR_JOBS.LAST_REQUESTED_AT.lt(utc(requestedBefore)))
                .execute();
    }

    /** Number of pending jobs per type that are due at {@code now}. */
    Map<JobType, Long> dueCounts(Instant now) {
        Map<JobType, Long> counts = new EnumMap<>(JobType.class);
        for (JobType type : JobType.values()) {
            counts.put(type, 0L);
        }
        dsl.select(COLLECTOR_JOBS.TYPE, count())
                .from(COLLECTOR_JOBS)
                .where(COLLECTOR_JOBS.STATE.eq(PENDING).and(COLLECTOR_JOBS.DUE_AT.le(utc(now))))
                .groupBy(COLLECTOR_JOBS.TYPE)
                .forEach(
                        row -> counts.put(JobType.of(row.value1()), row.value2().longValue()));
        return counts;
    }

    private static Condition stillClaimed(Job job) {
        return COLLECTOR_JOBS.ID.eq(job.id()).and(COLLECTOR_JOBS.CLAIMED_AT.eq(utc(job.claimedAt())));
    }

    private static int compareClaimOrder(CollectorJobsRecord a, CollectorJobsRecord b) {
        int byPriority = Integer.compare(b.getPriority(), a.getPriority());
        return byPriority != 0 ? byPriority : a.getDueAt().compareTo(b.getDueAt());
    }

    private static Job toJob(CollectorJobsRecord row) {
        return new Job(
                row.getId(),
                JobType.of(row.getType()),
                new Tag(row.getTarget()),
                row.getDueAt().toInstant(),
                row.getAttempts(),
                Objects.requireNonNull(row.getClaimedAt()).toInstant());
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
