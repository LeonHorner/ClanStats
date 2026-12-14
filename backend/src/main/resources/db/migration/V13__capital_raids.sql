-- Raid Weekends of the Clan Capital: the collector fetches each tracked clan's latest weekends.
ALTER TABLE collector_jobs DROP CONSTRAINT ck_collector_jobs_type;
ALTER TABLE collector_jobs
    ADD CONSTRAINT ck_collector_jobs_type
        CHECK (type IN ('clan', 'player', 'current_war', 'league_group', 'league_war', 'capital_raids'));

-- A tracked clan's Raid Weekend with the totals the API reports. Rewards are only known once the
-- weekend has ended.
CREATE TABLE capital_raid_weekends
(
    id                        bigint GENERATED ALWAYS AS IDENTITY,
    clan_id                   bigint      NOT NULL,
    start_time                timestamptz NOT NULL,
    end_time                  timestamptz NOT NULL,
    state                     text        NOT NULL,
    capital_total_loot        int         NOT NULL,
    raids_completed           int         NOT NULL,
    total_attacks             int         NOT NULL,
    enemy_districts_destroyed int         NOT NULL,
    offensive_reward          int,
    defensive_reward          int,
    updated_at                timestamptz NOT NULL,
    CONSTRAINT pk_capital_raid_weekends PRIMARY KEY (id),
    CONSTRAINT fk_capital_raid_weekends_clan FOREIGN KEY (clan_id) REFERENCES clans (id),
    CONSTRAINT uq_capital_raid_weekends_clan_start UNIQUE (clan_id, start_time),
    CONSTRAINT ck_capital_raid_weekends_state CHECK (state IN ('ongoing', 'ended')),
    CONSTRAINT ck_capital_raid_weekends_time_order CHECK (start_time < end_time),
    CONSTRAINT ck_capital_raid_weekends_totals CHECK (capital_total_loot >= 0 AND raids_completed >= 0
        AND total_attacks >= 0 AND enemy_districts_destroyed >= 0),
    CONSTRAINT ck_capital_raid_weekends_rewards CHECK (offensive_reward >= 0 AND defensive_reward >= 0)
);

-- Members who attacked during a weekend, as the API lists them. Players are referenced by tag like
-- war participants, because the list is what the game reported, whatever the membership history says.
CREATE TABLE capital_raid_members
(
    weekend_id         bigint  NOT NULL,
    player_tag         coc_tag NOT NULL,
    player_name        text    NOT NULL,
    attacks            int     NOT NULL,
    attack_limit       int     NOT NULL,
    bonus_attack_limit int     NOT NULL,
    capital_loot       int     NOT NULL,
    CONSTRAINT pk_capital_raid_members PRIMARY KEY (weekend_id, player_tag),
    CONSTRAINT fk_capital_raid_members_weekend FOREIGN KEY (weekend_id) REFERENCES capital_raid_weekends (id),
    CONSTRAINT ck_capital_raid_members_counts CHECK (attacks >= 0 AND attack_limit >= 0
        AND bonus_attack_limit >= 0 AND capital_loot >= 0)
);

CREATE INDEX ix_capital_raid_members_player ON capital_raid_members (player_tag);
