-- Players who asked for their data to be removed (CLANSTATS_EXCLUDED_PLAYERS). The collector removes
-- them from every API response before storing it, and their stored data is deleted once, when they
-- are added. Removing a tag from the configuration deletes its row and collection resumes.
CREATE TABLE excluded_players
(
    player_tag  coc_tag     NOT NULL,
    excluded_at timestamptz NOT NULL,
    CONSTRAINT pk_excluded_players PRIMARY KEY (player_tag)
);

-- Deleting a player deletes everything that belongs to them, so that removing a player is one
-- statement of the module that owns players and cannot fail on data of another module.
ALTER TABLE clan_memberships
    DROP CONSTRAINT fk_clan_memberships_player,
    ADD CONSTRAINT fk_clan_memberships_player FOREIGN KEY (player_id) REFERENCES players (id) ON DELETE CASCADE;

ALTER TABLE clan_games_results
    DROP CONSTRAINT fk_clan_games_results_player,
    ADD CONSTRAINT fk_clan_games_results_player FOREIGN KEY (player_id) REFERENCES players (id) ON DELETE CASCADE;

ALTER TABLE clan_games_observations
    DROP CONSTRAINT fk_clan_games_observations_player,
    ADD CONSTRAINT fk_clan_games_observations_player
        FOREIGN KEY (player_id) REFERENCES players (id) ON DELETE CASCADE;

ALTER TABLE donation_counters
    DROP CONSTRAINT fk_donation_counters_player,
    ADD CONSTRAINT fk_donation_counters_player FOREIGN KEY (player_id) REFERENCES players (id) ON DELETE CASCADE;

ALTER TABLE donation_gains
    DROP CONSTRAINT fk_donation_gains_player,
    ADD CONSTRAINT fk_donation_gains_player FOREIGN KEY (player_id) REFERENCES players (id) ON DELETE CASCADE;
