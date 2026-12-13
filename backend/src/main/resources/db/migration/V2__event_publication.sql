-- Event publication registry of Spring Modulith (schema version 2 for PostgreSQL), with
-- constraint and index names following the project conventions. Events between modules are
-- stored here until all their listeners have completed.
CREATE TABLE event_publication
(
    id                     uuid        NOT NULL,
    listener_id            text        NOT NULL,
    event_type             text        NOT NULL,
    serialized_event       text        NOT NULL,
    publication_date       timestamptz NOT NULL,
    completion_date        timestamptz,
    status                 text,
    completion_attempts    int,
    last_resubmission_date timestamptz,
    CONSTRAINT pk_event_publication PRIMARY KEY (id)
);

CREATE INDEX ix_event_publication_serialized_event ON event_publication USING hash (serialized_event);
CREATE INDEX ix_event_publication_completion_date ON event_publication (completion_date);
