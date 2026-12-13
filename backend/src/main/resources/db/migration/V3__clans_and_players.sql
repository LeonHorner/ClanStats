-- Player and clan tags in normalized form: '#' followed by the characters the game uses.
CREATE DOMAIN coc_tag AS text
    CONSTRAINT ck_coc_tag_format CHECK (VALUE ~ '^#[0289PYLQGRJCUV]+$');

-- Clans whose data is collected. Filled from configuration in version 1.0.0; prepared for
-- self-service registration. The tag identifies the clan even before its data was fetched.
CREATE TABLE tracked_clans
(
    id       bigint GENERATED ALWAYS AS IDENTITY,
    clan_tag coc_tag     NOT NULL,
    status   text        NOT NULL,
    priority int         NOT NULL DEFAULT 0,
    added_at timestamptz NOT NULL,
    CONSTRAINT pk_tracked_clans PRIMARY KEY (id),
    CONSTRAINT uq_tracked_clans_clan_tag UNIQUE (clan_tag),
    CONSTRAINT ck_tracked_clans_status CHECK (status IN ('active', 'inactive'))
);

-- Latest known state of every clan seen by the collector (tracked clans and war opponents).
CREATE TABLE clans
(
    id         bigint GENERATED ALWAYS AS IDENTITY,
    tag        coc_tag     NOT NULL,
    name       text        NOT NULL,
    badge_url  text,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_clans PRIMARY KEY (id),
    CONSTRAINT uq_clans_tag UNIQUE (tag)
);

-- Latest known state of every player seen in a tracked clan.
CREATE TABLE players
(
    id              bigint GENERATED ALWAYS AS IDENTITY,
    tag             coc_tag     NOT NULL,
    name            text        NOT NULL,
    town_hall_level int         NOT NULL,
    updated_at      timestamptz NOT NULL,
    CONSTRAINT pk_players PRIMARY KEY (id),
    CONSTRAINT uq_players_tag UNIQUE (tag),
    CONSTRAINT ck_players_town_hall_level CHECK (town_hall_level >= 1)
);

-- Membership history. joined_at and left_at are the times the change was first observed, so
-- they are accurate to the collection interval. An open membership has no left_at.
CREATE TABLE clan_memberships
(
    id        bigint GENERATED ALWAYS AS IDENTITY,
    clan_id   bigint      NOT NULL,
    player_id bigint      NOT NULL,
    role      text        NOT NULL,
    joined_at timestamptz NOT NULL,
    left_at   timestamptz,
    CONSTRAINT pk_clan_memberships PRIMARY KEY (id),
    CONSTRAINT fk_clan_memberships_clan FOREIGN KEY (clan_id) REFERENCES clans (id),
    CONSTRAINT fk_clan_memberships_player FOREIGN KEY (player_id) REFERENCES players (id),
    CONSTRAINT ck_clan_memberships_role CHECK (role IN ('member', 'elder', 'co_leader', 'leader')),
    CONSTRAINT ck_clan_memberships_left_after_joined CHECK (left_at >= joined_at)
);

CREATE INDEX ix_clan_memberships_clan ON clan_memberships (clan_id);
CREATE INDEX ix_clan_memberships_player ON clan_memberships (player_id);
-- A player is a member of at most one clan at a time.
CREATE UNIQUE INDEX uq_clan_memberships_open_player ON clan_memberships (player_id) WHERE left_at IS NULL;
