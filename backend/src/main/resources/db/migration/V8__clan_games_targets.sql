-- Clan Games targets: the minimum points a clan expects from each member. A target applies to
-- events starting at or after valid_from until a later target of the same scope replaces it; a
-- clan's own target takes precedence over the installation default (clan_tag NULL). Targets are
-- identified by the clan tag instead of clans.id, so they can be configured before the clan was
-- collected. Filled from configuration in version 1.0.0; prepared for clan settings.
CREATE TABLE clan_games_targets
(
    id         bigint GENERATED ALWAYS AS IDENTITY,
    clan_tag   coc_tag,
    valid_from timestamptz NOT NULL,
    points     int         NOT NULL,
    CONSTRAINT pk_clan_games_targets PRIMARY KEY (id),
    CONSTRAINT uq_clan_games_targets_clan_valid_from UNIQUE NULLS NOT DISTINCT (clan_tag, valid_from),
    CONSTRAINT ck_clan_games_targets_points CHECK (points > 0)
);

-- Points by Town Hall level: an entry applies from its level upwards until the next entry.
CREATE TABLE clan_games_target_town_halls
(
    target_id  bigint NOT NULL,
    from_level int    NOT NULL,
    points     int    NOT NULL,
    CONSTRAINT pk_clan_games_target_town_halls PRIMARY KEY (target_id, from_level),
    CONSTRAINT fk_clan_games_target_town_halls_target FOREIGN KEY (target_id)
        REFERENCES clan_games_targets (id) ON DELETE CASCADE,
    CONSTRAINT ck_clan_games_target_town_halls_from_level CHECK (from_level >= 1),
    CONSTRAINT ck_clan_games_target_town_halls_points CHECK (points > 0)
);

-- The player's Town Hall level at the baseline observation, which decides the target. NULL for
-- results stored before this column existed; the base points of the target apply to them.
ALTER TABLE clan_games_results
    ADD COLUMN baseline_town_hall_level int,
    ADD CONSTRAINT ck_clan_games_results_baseline_town_hall_level CHECK (baseline_town_hall_level >= 1);
