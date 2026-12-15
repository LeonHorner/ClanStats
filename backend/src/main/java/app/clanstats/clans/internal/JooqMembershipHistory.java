package app.clanstats.clans.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.jooq.impl.DSL.min;

import app.clanstats.clans.MembershipHistory;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Memberships at a point in time. A clan's members count as observed from its earliest recorded
 * membership on; before that, membership is unknown.
 */
@Component
@Transactional(readOnly = true)
class JooqMembershipHistory implements MembershipHistory {

    private final DSLContext dsl;

    JooqMembershipHistory(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Optional<Set<Tag>> membersAt(Tag clanTag, Instant at) {
        OffsetDateTime time = at.atOffset(ZoneOffset.UTC);
        boolean observed = dsl.fetchExists(dsl.selectOne()
                .from(CLAN_MEMBERSHIPS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_MEMBERSHIPS.CLAN_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(CLAN_MEMBERSHIPS.JOINED_AT.le(time)));
        if (!observed) {
            return Optional.empty();
        }
        var members = dsl.select(PLAYERS.TAG)
                .from(CLAN_MEMBERSHIPS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_MEMBERSHIPS.CLAN_ID))
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(CLAN_MEMBERSHIPS.PLAYER_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(CLAN_MEMBERSHIPS.JOINED_AT.le(time))
                .and(CLAN_MEMBERSHIPS.LEFT_AT.isNull().or(CLAN_MEMBERSHIPS.LEFT_AT.gt(time)))
                .fetch(row -> new Tag(row.value1()));
        return Optional.of(Set.copyOf(members));
    }

    @Override
    public Map<Tag, Instant> joinedBetween(Tag clanTag, Instant from, Instant to) {
        Map<Tag, Instant> joined = new LinkedHashMap<>();
        dsl.select(PLAYERS.TAG, min(CLAN_MEMBERSHIPS.JOINED_AT))
                .from(CLAN_MEMBERSHIPS)
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_MEMBERSHIPS.CLAN_ID))
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(CLAN_MEMBERSHIPS.PLAYER_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(CLAN_MEMBERSHIPS.JOINED_AT.gt(from.atOffset(ZoneOffset.UTC)))
                .and(CLAN_MEMBERSHIPS.JOINED_AT.le(to.atOffset(ZoneOffset.UTC)))
                .groupBy(PLAYERS.TAG)
                .orderBy(PLAYERS.TAG)
                .forEach(row -> joined.put(new Tag(row.value1()), row.value2().toInstant()));
        return joined;
    }
}
