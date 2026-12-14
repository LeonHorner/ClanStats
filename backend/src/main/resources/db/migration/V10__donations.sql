-- Donations derived from the clan member lists. The game's counters reset when a player changes
-- clans and at the end of a season, so ClanStats stores gains instead of counter values.

-- The latest counters of each member of a clan, to compute the next gain. A row whose observed_at
-- is older than the clan's latest snapshot belongs to a player who left; the player counts from
-- zero on return.
CREATE TABLE donation_counters
(
    clan_id     bigint      NOT NULL,
    player_id   bigint      NOT NULL,
    observed_at timestamptz NOT NULL,
    donated     int         NOT NULL,
    received    int         NOT NULL,
    CONSTRAINT pk_donation_counters PRIMARY KEY (clan_id, player_id),
    CONSTRAINT fk_donation_counters_clan FOREIGN KEY (clan_id) REFERENCES clans (id),
    CONSTRAINT fk_donation_counters_player FOREIGN KEY (player_id) REFERENCES players (id),
    CONSTRAINT ck_donation_counters_donated CHECK (donated >= 0),
    CONSTRAINT ck_donation_counters_received CHECK (received >= 0)
);

CREATE INDEX ix_donation_counters_player ON donation_counters (player_id);

-- Troops donated and received by a member between two snapshots of the clan. Only gains are
-- stored, about one row per active member and hour, so the table is not partitioned.
CREATE TABLE donation_gains
(
    id            bigint GENERATED ALWAYS AS IDENTITY,
    clan_id       bigint      NOT NULL,
    player_id     bigint      NOT NULL,
    observed_from timestamptz NOT NULL,
    observed_to   timestamptz NOT NULL,
    donated       int         NOT NULL,
    received      int         NOT NULL,
    CONSTRAINT pk_donation_gains PRIMARY KEY (id),
    CONSTRAINT fk_donation_gains_clan FOREIGN KEY (clan_id) REFERENCES clans (id),
    CONSTRAINT fk_donation_gains_player FOREIGN KEY (player_id) REFERENCES players (id),
    CONSTRAINT uq_donation_gains_clan_player_observed_to UNIQUE (clan_id, player_id, observed_to),
    CONSTRAINT ck_donation_gains_observed_after_from CHECK (observed_to > observed_from),
    CONSTRAINT ck_donation_gains_donated CHECK (donated >= 0),
    CONSTRAINT ck_donation_gains_received CHECK (received >= 0),
    CONSTRAINT ck_donation_gains_not_empty CHECK (donated > 0 OR received > 0)
);

CREATE INDEX ix_donation_gains_player ON donation_gains (player_id, observed_to);

-- Season starts per clan: the first snapshot of the clan and every snapshot in which most members'
-- counters were reset.
CREATE TABLE donation_seasons
(
    clan_id    bigint      NOT NULL,
    started_at timestamptz NOT NULL,
    CONSTRAINT pk_donation_seasons PRIMARY KEY (clan_id, started_at),
    CONSTRAINT fk_donation_seasons_clan FOREIGN KEY (clan_id) REFERENCES clans (id)
);
