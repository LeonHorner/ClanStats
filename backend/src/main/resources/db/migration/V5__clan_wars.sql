-- Regular clan wars from the perspective of a tracked clan. A war between two tracked clans is
-- stored once per side. The opponent is stored inline because it is usually not tracked.
CREATE TABLE clan_wars
(
    id                     bigint GENERATED ALWAYS AS IDENTITY,
    clan_id                bigint        NOT NULL,
    opponent_tag           coc_tag       NOT NULL,
    opponent_name          text          NOT NULL,
    opponent_badge_url     text,
    state                  text          NOT NULL,
    team_size              int           NOT NULL,
    attacks_per_member     int           NOT NULL,
    preparation_start_time timestamptz   NOT NULL,
    start_time             timestamptz   NOT NULL,
    end_time               timestamptz   NOT NULL,
    clan_stars             int           NOT NULL,
    clan_destruction       numeric(6, 3) NOT NULL,
    opponent_stars         int           NOT NULL,
    opponent_destruction   numeric(6, 3) NOT NULL,
    result                 text,
    updated_at             timestamptz   NOT NULL,
    CONSTRAINT pk_clan_wars PRIMARY KEY (id),
    CONSTRAINT fk_clan_wars_clan FOREIGN KEY (clan_id) REFERENCES clans (id),
    CONSTRAINT uq_clan_wars_clan_preparation_start UNIQUE (clan_id, preparation_start_time),
    CONSTRAINT ck_clan_wars_state CHECK (state IN ('preparation', 'in_war', 'ended')),
    CONSTRAINT ck_clan_wars_result CHECK (result IN ('win', 'lose', 'tie')),
    CONSTRAINT ck_clan_wars_result_only_when_ended CHECK (result IS NULL OR state = 'ended'),
    CONSTRAINT ck_clan_wars_time_order CHECK (preparation_start_time <= start_time AND start_time <= end_time),
    CONSTRAINT ck_clan_wars_team_size CHECK (team_size > 0),
    CONSTRAINT ck_clan_wars_attacks_per_member CHECK (attacks_per_member > 0),
    CONSTRAINT ck_clan_wars_stars CHECK (clan_stars >= 0 AND opponent_stars >= 0),
    CONSTRAINT ck_clan_wars_destruction CHECK (clan_destruction BETWEEN 0 AND 100
        AND opponent_destruction BETWEEN 0 AND 100)
);

-- Members of both sides of a war. Players are referenced by tag because opponents are not
-- stored in the players table.
CREATE TABLE clan_war_participants
(
    id              bigint GENERATED ALWAYS AS IDENTITY,
    war_id          bigint NOT NULL,
    side            text   NOT NULL,
    player_tag      coc_tag NOT NULL,
    player_name     text   NOT NULL,
    town_hall_level int    NOT NULL,
    map_position    int    NOT NULL,
    CONSTRAINT pk_clan_war_participants PRIMARY KEY (id),
    CONSTRAINT fk_clan_war_participants_war FOREIGN KEY (war_id) REFERENCES clan_wars (id),
    CONSTRAINT uq_clan_war_participants_war_player UNIQUE (war_id, player_tag),
    CONSTRAINT ck_clan_war_participants_side CHECK (side IN ('clan', 'opponent')),
    CONSTRAINT ck_clan_war_participants_town_hall_level CHECK (town_hall_level >= 1),
    CONSTRAINT ck_clan_war_participants_map_position CHECK (map_position >= 1)
);

CREATE INDEX ix_clan_war_participants_player ON clan_war_participants (player_tag);

-- Attacks of both sides of a war; attack_order is unique within a war.
CREATE TABLE clan_war_attacks
(
    id                     bigint GENERATED ALWAYS AS IDENTITY,
    war_id                 bigint        NOT NULL,
    side                   text          NOT NULL,
    attack_order           int           NOT NULL,
    attacker_tag           coc_tag       NOT NULL,
    defender_tag           coc_tag       NOT NULL,
    stars                  int           NOT NULL,
    destruction_percentage numeric(6, 3) NOT NULL,
    duration_seconds       int,
    CONSTRAINT pk_clan_war_attacks PRIMARY KEY (id),
    CONSTRAINT fk_clan_war_attacks_war FOREIGN KEY (war_id) REFERENCES clan_wars (id),
    CONSTRAINT uq_clan_war_attacks_war_order UNIQUE (war_id, attack_order),
    CONSTRAINT ck_clan_war_attacks_side CHECK (side IN ('clan', 'opponent')),
    CONSTRAINT ck_clan_war_attacks_attack_order CHECK (attack_order >= 1),
    CONSTRAINT ck_clan_war_attacks_stars CHECK (stars BETWEEN 0 AND 3),
    CONSTRAINT ck_clan_war_attacks_destruction CHECK (destruction_percentage BETWEEN 0 AND 100),
    CONSTRAINT ck_clan_war_attacks_duration CHECK (duration_seconds >= 0)
);

CREATE INDEX ix_clan_war_attacks_attacker ON clan_war_attacks (attacker_tag);
