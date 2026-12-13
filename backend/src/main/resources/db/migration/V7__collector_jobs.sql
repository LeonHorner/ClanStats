-- Persistent job queue of the collector. Every target (a clan, a player, a clan's current war) has
-- one recurring job; after each run the job is rescheduled by updating due_at. Workers claim due
-- jobs with FOR UPDATE SKIP LOCKED. A running job whose claim is older than the lease is claimed
-- again, so jobs survive crashes and restarts.
CREATE TABLE collector_jobs
(
    id                bigint GENERATED ALWAYS AS IDENTITY,
    type              text        NOT NULL,
    target            coc_tag     NOT NULL,
    state             text        NOT NULL DEFAULT 'pending',
    priority          int         NOT NULL,
    due_at            timestamptz NOT NULL,
    attempts          int         NOT NULL DEFAULT 0,
    claimed_at        timestamptz,
    -- Last time a clan fetch (or the configuration) asked for this target; player jobs that are no
    -- longer requested by any tracked clan expire.
    last_requested_at timestamptz NOT NULL,
    last_error        text,
    CONSTRAINT pk_collector_jobs PRIMARY KEY (id),
    CONSTRAINT uq_collector_jobs_type_target UNIQUE (type, target),
    CONSTRAINT ck_collector_jobs_type CHECK (type IN ('clan', 'player', 'current_war')),
    CONSTRAINT ck_collector_jobs_state CHECK (state IN ('pending', 'running')),
    CONSTRAINT ck_collector_jobs_attempts CHECK (attempts >= 0),
    CONSTRAINT ck_collector_jobs_claimed_when_running CHECK ((state = 'running') = (claimed_at IS NOT NULL))
);

CREATE INDEX ix_collector_jobs_pending_due ON collector_jobs (due_at) WHERE state = 'pending';
