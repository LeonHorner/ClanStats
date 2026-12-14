-- Clan War League: the collector fetches each tracked clan's league group and every war listed in
-- its rounds.
ALTER TABLE collector_jobs DROP CONSTRAINT ck_collector_jobs_type;
ALTER TABLE collector_jobs
    ADD CONSTRAINT ck_collector_jobs_type
        CHECK (type IN ('clan', 'player', 'current_war', 'league_group', 'league_war'));

-- A tracked clan's league group of one league season (a calendar month, for example 2026-12).
CREATE TABLE clan_war_league_groups
(
    id         bigint GENERATED ALWAYS AS IDENTITY,
    clan_id    bigint      NOT NULL,
    season     text        NOT NULL,
    state      text        NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_clan_war_league_groups PRIMARY KEY (id),
    CONSTRAINT fk_clan_war_league_groups_clan FOREIGN KEY (clan_id) REFERENCES clans (id),
    CONSTRAINT uq_clan_war_league_groups_clan_season UNIQUE (clan_id, season),
    CONSTRAINT ck_clan_war_league_groups_season CHECK (season ~ '^[0-9]{4}-(0[1-9]|1[0-2])$'),
    CONSTRAINT ck_clan_war_league_groups_state CHECK (state IN ('preparation', 'in_war', 'ended'))
);

-- The war tags of each round of a group: all wars of the round, of which one is the clan's own.
-- A league war is assigned to its season and round through this table.
CREATE TABLE clan_war_league_rounds
(
    id       bigint GENERATED ALWAYS AS IDENTITY,
    group_id bigint  NOT NULL,
    round    int     NOT NULL,
    war_tag  coc_tag NOT NULL,
    CONSTRAINT pk_clan_war_league_rounds PRIMARY KEY (id),
    CONSTRAINT fk_clan_war_league_rounds_group FOREIGN KEY (group_id) REFERENCES clan_war_league_groups (id),
    CONSTRAINT uq_clan_war_league_rounds_group_war_tag UNIQUE (group_id, war_tag),
    CONSTRAINT ck_clan_war_league_rounds_round CHECK (round >= 1)
);

CREATE INDEX ix_clan_war_league_rounds_war_tag ON clan_war_league_rounds (war_tag);

-- League wars are stored with the regular wars; these columns are set only for league wars.
ALTER TABLE clan_wars
    ADD COLUMN league_group_id bigint,
    ADD COLUMN league_round    int,
    ADD COLUMN war_tag         coc_tag,
    ADD CONSTRAINT fk_clan_wars_league_group FOREIGN KEY (league_group_id) REFERENCES clan_war_league_groups (id),
    ADD CONSTRAINT uq_clan_wars_league_group_round UNIQUE (league_group_id, league_round),
    ADD CONSTRAINT ck_clan_wars_league_fields
        CHECK ((league_group_id IS NULL) = (league_round IS NULL) AND (league_round IS NULL) = (war_tag IS NULL)),
    ADD CONSTRAINT ck_clan_wars_league_round CHECK (league_round >= 1);
