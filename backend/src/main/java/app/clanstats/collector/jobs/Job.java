package app.clanstats.collector.jobs;

import app.clanstats.coc.Tag;
import java.time.Instant;

/**
 * A claimed job.
 *
 * @param attempts failed attempts since the last success
 * @param claimedAt when this worker claimed the job; completing it requires the same claim
 */
record Job(long id, JobType type, Tag target, Instant dueAt, int attempts, Instant claimedAt) {}
