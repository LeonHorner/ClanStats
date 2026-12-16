package app.clanstats.clans.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.jooq.impl.DSL.excluded;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** Stores clans, players and memberships. Rows are only overwritten by newer observations. */
@Component
class ClanRepository {

    /** A player as observed at a point in time. */
    record PlayerData(Tag tag, String name, int townHallLevel) {}

    private final DSLContext dsl;

    ClanRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    Optional<Long> clanId(Tag tag) {
        return dsl.select(CLANS.ID).from(CLANS).where(CLANS.TAG.eq(tag.value())).fetchOptional(CLANS.ID);
    }

    Optional<Instant> clanUpdatedAt(Tag tag) {
        return dsl.select(CLANS.UPDATED_AT)
                .from(CLANS)
                .where(CLANS.TAG.eq(tag.value()))
                .fetchOptional(CLANS.UPDATED_AT)
                .map(OffsetDateTime::toInstant);
    }

    /** Creates or updates the clan and returns its id. */
    long upsertClan(ClanResponse clan, Instant observedAt) {
        dsl.insertInto(CLANS)
                .set(CLANS.TAG, clan.tag().value())
                .set(CLANS.NAME, clan.name())
                .set(CLANS.BADGE_URL, clan.badgeUrl())
                .set(CLANS.UPDATED_AT, utc(observedAt))
                .onConflict(CLANS.TAG)
                .doUpdate()
                .set(CLANS.NAME, clan.name())
                .set(CLANS.BADGE_URL, clan.badgeUrl())
                .set(CLANS.UPDATED_AT, utc(observedAt))
                .where(CLANS.UPDATED_AT.le(utc(observedAt)))
                .execute();
        return dsl.selectFrom(CLANS)
                .where(CLANS.TAG.eq(clan.tag().value()))
                .fetchSingle()
                .getId();
    }

    /** Creates or updates the players and returns their ids by tag. */
    Map<Tag, Long> upsertPlayers(Collection<PlayerData> players, Instant observedAt) {
        if (players.isEmpty()) {
            return Map.of();
        }
        var insert = dsl.insertInto(PLAYERS, PLAYERS.TAG, PLAYERS.NAME, PLAYERS.TOWN_HALL_LEVEL, PLAYERS.UPDATED_AT);
        for (PlayerData player : players) {
            insert = insert.values(player.tag().value(), player.name(), player.townHallLevel(), utc(observedAt));
        }
        insert.onConflict(PLAYERS.TAG)
                .doUpdate()
                .set(PLAYERS.NAME, excluded(PLAYERS.NAME))
                .set(PLAYERS.TOWN_HALL_LEVEL, excluded(PLAYERS.TOWN_HALL_LEVEL))
                .set(PLAYERS.UPDATED_AT, excluded(PLAYERS.UPDATED_AT))
                .where(PLAYERS.UPDATED_AT.le(utc(observedAt)))
                .execute();
        return playerIds(players.stream().map(PlayerData::tag).toList());
    }

    Map<Tag, Long> playerIds(Collection<Tag> tags) {
        Map<Tag, Long> ids = new HashMap<>();
        if (tags.isEmpty()) {
            return ids;
        }
        dsl.select(PLAYERS.TAG, PLAYERS.ID)
                .from(PLAYERS)
                .where(PLAYERS.TAG.in(tags.stream().map(Tag::value).toList()))
                .forEach(row -> ids.put(new Tag(row.value1()), row.value2()));
        return ids;
    }

    /** Open memberships of a clan: role by player tag. */
    Map<Tag, Role> openMemberships(long clanId) {
        Map<Tag, Role> open = new HashMap<>();
        dsl.select(PLAYERS.TAG, CLAN_MEMBERSHIPS.ROLE)
                .from(CLAN_MEMBERSHIPS)
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(CLAN_MEMBERSHIPS.PLAYER_ID))
                .where(CLAN_MEMBERSHIPS.CLAN_ID.eq(clanId).and(CLAN_MEMBERSHIPS.LEFT_AT.isNull()))
                .forEach(row -> open.put(new Tag(row.value1()), Role.of(row.value2())));
        return open;
    }

    /** Closes the open memberships of the players in the clan. */
    void leave(long clanId, Collection<Long> playerIds, Instant observedAt) {
        if (playerIds.isEmpty()) {
            return;
        }
        dsl.update(CLAN_MEMBERSHIPS)
                .set(CLAN_MEMBERSHIPS.LEFT_AT, utc(observedAt))
                .where(CLAN_MEMBERSHIPS.CLAN_ID.eq(clanId))
                .and(CLAN_MEMBERSHIPS.PLAYER_ID.in(playerIds))
                .and(CLAN_MEMBERSHIPS.LEFT_AT.isNull())
                .execute();
    }

    /** Closes the players' open memberships in other clans and opens one in this clan. */
    void join(long clanId, Map<Long, Role> roles, Instant observedAt) {
        if (roles.isEmpty()) {
            return;
        }
        dsl.update(CLAN_MEMBERSHIPS)
                .set(CLAN_MEMBERSHIPS.LEFT_AT, utc(observedAt))
                .where(CLAN_MEMBERSHIPS.PLAYER_ID.in(roles.keySet()))
                .and(CLAN_MEMBERSHIPS.CLAN_ID.ne(clanId))
                .and(CLAN_MEMBERSHIPS.LEFT_AT.isNull())
                .execute();
        var insert = dsl.insertInto(
                CLAN_MEMBERSHIPS,
                CLAN_MEMBERSHIPS.CLAN_ID,
                CLAN_MEMBERSHIPS.PLAYER_ID,
                CLAN_MEMBERSHIPS.ROLE,
                CLAN_MEMBERSHIPS.JOINED_AT);
        for (var entry : roles.entrySet()) {
            insert = insert.values(clanId, entry.getKey(), entry.getValue().value(), utc(observedAt));
        }
        insert.execute();
    }

    void changeRoles(long clanId, Map<Long, Role> roles) {
        roles.forEach((playerId, role) -> dsl.update(CLAN_MEMBERSHIPS)
                .set(CLAN_MEMBERSHIPS.ROLE, role.value())
                .where(CLAN_MEMBERSHIPS.CLAN_ID.eq(clanId))
                .and(CLAN_MEMBERSHIPS.PLAYER_ID.eq(playerId))
                .and(CLAN_MEMBERSHIPS.LEFT_AT.isNull())
                .execute());
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    static List<PlayerData> players(List<ClanResponse.Member> members) {
        return members.stream()
                .map(member -> new PlayerData(member.tag(), member.name(), member.townHallLevel()))
                .toList();
    }

    /** Deletes a player; their memberships and the data other modules keep about them go with them. */
    void deletePlayer(Tag tag) {
        dsl.deleteFrom(PLAYERS).where(PLAYERS.TAG.eq(tag.value())).execute();
    }
}
