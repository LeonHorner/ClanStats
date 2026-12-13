-- Clan Games events with the rules that applied to them. Maintained through configuration or an
-- administrative command, so schedule changes need no release.
CREATE TABLE clan_games_events
(
    id         bigint GENERATED ALWAYS AS IDENTITY,
    starts_at  timestamptz NOT NULL,
    ends_at    timestamptz NOT NULL,
    points_cap int         NOT NULL,
    CONSTRAINT pk_clan_games_events PRIMARY KEY (id),
    CONSTRAINT ck_clan_games_events_ends_after_starts CHECK (ends_at > starts_at),
    CONSTRAINT ck_clan_games_events_points_cap CHECK (points_cap > 0),
    -- Events never overlap, so every point in time belongs to at most one event.
    CONSTRAINT ex_clan_games_events_no_overlap EXCLUDE USING gist (tstzrange(starts_at, ends_at) WITH &&)
);

-- Per-player result of one Clan Games event, derived from the lifetime "Games Champion"
-- achievement counter: points = min(latest_value - baseline_value, points cap of the event).
-- clan_id is the clan the player belonged to at the latest observation.
CREATE TABLE clan_games_results
(
    id                   bigint GENERATED ALWAYS AS IDENTITY,
    event_id             bigint      NOT NULL,
    player_id            bigint      NOT NULL,
    clan_id              bigint      NOT NULL,
    baseline_value       bigint      NOT NULL,
    baseline_observed_at timestamptz NOT NULL,
    latest_value         bigint      NOT NULL,
    latest_observed_at   timestamptz NOT NULL,
    points               int         NOT NULL,
    CONSTRAINT pk_clan_games_results PRIMARY KEY (id),
    CONSTRAINT fk_clan_games_results_event FOREIGN KEY (event_id) REFERENCES clan_games_events (id),
    CONSTRAINT fk_clan_games_results_player FOREIGN KEY (player_id) REFERENCES players (id),
    CONSTRAINT fk_clan_games_results_clan FOREIGN KEY (clan_id) REFERENCES clans (id),
    CONSTRAINT uq_clan_games_results_event_player UNIQUE (event_id, player_id),
    CONSTRAINT ck_clan_games_results_points CHECK (points >= 0),
    CONSTRAINT ck_clan_games_results_latest_not_below_baseline CHECK (latest_value >= baseline_value),
    CONSTRAINT ck_clan_games_results_latest_after_baseline CHECK (latest_observed_at >= baseline_observed_at)
);

CREATE INDEX ix_clan_games_results_player ON clan_games_results (player_id);
CREATE INDEX ix_clan_games_results_clan ON clan_games_results (clan_id);
