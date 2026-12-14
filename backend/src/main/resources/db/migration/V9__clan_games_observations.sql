-- Observed values of a player's lifetime Clan Games counter during an event and its settle window,
-- from which points per day and the progress are derived. Only changes are stored: a value equal to
-- the previous observation adds nothing. Points follow from the baseline of the player's result in
-- clan_games_results, so a later, more exact baseline needs no rewrite of these rows.
CREATE TABLE clan_games_observations
(
    event_id    bigint      NOT NULL,
    player_id   bigint      NOT NULL,
    observed_at timestamptz NOT NULL,
    value       bigint      NOT NULL,
    CONSTRAINT pk_clan_games_observations PRIMARY KEY (event_id, player_id, observed_at),
    CONSTRAINT fk_clan_games_observations_event FOREIGN KEY (event_id) REFERENCES clan_games_events (id),
    CONSTRAINT fk_clan_games_observations_player FOREIGN KEY (player_id) REFERENCES players (id),
    CONSTRAINT ck_clan_games_observations_value CHECK (value >= 0)
);

CREATE INDEX ix_clan_games_observations_player ON clan_games_observations (player_id);
