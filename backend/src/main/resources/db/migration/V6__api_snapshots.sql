-- Raw responses of the Clash of Clans API, stored before processing so that statistics can be
-- recomputed. Partitioned by month of fetched_at; the collector creates upcoming partitions and
-- drops partitions older than the configured retention (12 months by default). The primary key
-- includes the partition key, as PostgreSQL requires.
CREATE TABLE api_snapshots
(
    id           bigint GENERATED ALWAYS AS IDENTITY,
    fetched_at   timestamptz NOT NULL,
    resource     text        NOT NULL,
    resource_tag text        NOT NULL,
    status_code  int         NOT NULL,
    payload      jsonb,
    CONSTRAINT pk_api_snapshots PRIMARY KEY (id, fetched_at),
    CONSTRAINT ck_api_snapshots_status_code CHECK (status_code BETWEEN 100 AND 599)
) PARTITION BY RANGE (fetched_at);

-- Large payloads are compressed by PostgreSQL (TOAST); lz4 is faster than the default pglz.
ALTER TABLE api_snapshots ALTER COLUMN payload SET COMPRESSION lz4;

CREATE INDEX ix_api_snapshots_resource ON api_snapshots (resource, resource_tag, fetched_at);
