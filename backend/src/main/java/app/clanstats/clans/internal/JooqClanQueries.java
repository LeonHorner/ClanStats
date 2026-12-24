package app.clanstats.clans.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static app.clanstats.jooq.Tables.TRACKED_CLANS;
import static org.jooq.impl.DSL.case_;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.lower;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.row;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.val;

import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import java.util.List;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SelectConditionStep;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
class JooqClanQueries implements ClanQueries {

    private static final Field<Integer> MEMBER_COUNT = field(selectCount()
                    .from(CLAN_MEMBERSHIPS)
                    .where(CLAN_MEMBERSHIPS.CLAN_ID.eq(CLANS.ID))
                    .and(CLAN_MEMBERSHIPS.LEFT_AT.isNull()))
            .as("member_count");

    private static final Condition IS_TRACKED = hasTrackingStatus("active");

    private static final Condition IS_FORMERLY_TRACKED = hasTrackingStatus("inactive");

    private static final Field<Boolean> TRACKED = field(IS_TRACKED).as("tracked");

    private static final Field<Boolean> FORMERLY_TRACKED =
            field(IS_FORMERLY_TRACKED).as("formerly_tracked");

    private static final Field<Integer> ROLE_RANK = case_(CLAN_MEMBERSHIPS.ROLE)
            .when("leader", 0)
            .when("co_leader", 1)
            .when("elder", 2)
            .otherwise(3);

    private final DSLContext dsl;

    JooqClanQueries(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<ClanView> trackedClans() {
        return clansByName(IS_TRACKED);
    }

    @Override
    public List<ClanView> trackedAndFormerClans() {
        return clansByName(IS_TRACKED.or(IS_FORMERLY_TRACKED));
    }

    @Override
    public Optional<ClanView> clan(Tag tag) {
        return clans(CLANS.TAG.eq(tag.value())).fetchOptional().map(JooqClanQueries::clan);
    }

    @Override
    public Optional<List<MemberView>> members(Tag clanTag) {
        var clanId = dsl.select(CLANS.ID)
                .from(CLANS)
                .where(CLANS.TAG.eq(clanTag.value()))
                .fetchOptional(CLANS.ID);
        if (clanId.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(dsl.select(
                        PLAYERS.TAG,
                        PLAYERS.NAME,
                        CLAN_MEMBERSHIPS.ROLE,
                        PLAYERS.TOWN_HALL_LEVEL,
                        CLAN_MEMBERSHIPS.JOINED_AT)
                .from(CLAN_MEMBERSHIPS)
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(CLAN_MEMBERSHIPS.PLAYER_ID))
                .where(CLAN_MEMBERSHIPS.CLAN_ID.eq(clanId.get()))
                .and(CLAN_MEMBERSHIPS.LEFT_AT.isNull())
                .orderBy(ROLE_RANK, PLAYERS.NAME, PLAYERS.TAG)
                .fetch(row -> new MemberView(
                        new Tag(row.value1()),
                        row.value2(),
                        row.value3(),
                        row.value4(),
                        row.value5().toInstant())));
    }

    @Override
    public Optional<PlayerView> player(Tag tag) {
        return dsl.select(
                        PLAYERS.TAG,
                        PLAYERS.NAME,
                        PLAYERS.TOWN_HALL_LEVEL,
                        PLAYERS.UPDATED_AT,
                        CLANS.TAG,
                        CLANS.NAME,
                        CLAN_MEMBERSHIPS.ROLE,
                        CLAN_MEMBERSHIPS.JOINED_AT)
                .from(PLAYERS)
                .leftJoin(CLAN_MEMBERSHIPS)
                .on(CLAN_MEMBERSHIPS.PLAYER_ID.eq(PLAYERS.ID).and(CLAN_MEMBERSHIPS.LEFT_AT.isNull()))
                .leftJoin(CLANS)
                .on(CLANS.ID.eq(CLAN_MEMBERSHIPS.CLAN_ID))
                .where(PLAYERS.TAG.eq(tag.value()))
                .fetchOptional(row -> new PlayerView(
                        new Tag(row.value1()),
                        row.value2(),
                        row.value3(),
                        row.value5() == null
                                ? null
                                : new CurrentClan(
                                        new Tag(row.value5()),
                                        row.value6(),
                                        row.value7(),
                                        row.value8().toInstant()),
                        row.value4().toInstant()));
    }

    @Override
    public List<PlayerMatchView> searchPlayers(String text, int limit, @Nullable PlayerPosition after) {
        Condition match = PLAYERS.NAME.containsIgnoreCase(text).or(PLAYERS.TAG.containsIgnoreCase(text));
        Condition page = after == null
                ? noCondition()
                : row(lower(PLAYERS.NAME), PLAYERS.TAG)
                        .gt(lower(val(after.name())), val(after.tag().value()));
        return dsl.select(PLAYERS.TAG, PLAYERS.NAME, CLANS.TAG, CLANS.NAME)
                .from(PLAYERS)
                .leftJoin(CLAN_MEMBERSHIPS)
                .on(CLAN_MEMBERSHIPS.PLAYER_ID.eq(PLAYERS.ID).and(CLAN_MEMBERSHIPS.LEFT_AT.isNull()))
                .leftJoin(CLANS)
                .on(CLANS.ID.eq(CLAN_MEMBERSHIPS.CLAN_ID))
                .where(match)
                .and(page)
                .orderBy(lower(PLAYERS.NAME), PLAYERS.TAG)
                .limit(limit)
                .fetch(row -> new PlayerMatchView(
                        new Tag(row.value1()),
                        row.value2(),
                        row.value3() == null ? null : new ClanRef(new Tag(row.value3()), row.value4())));
    }

    private static Condition hasTrackingStatus(String status) {
        return exists(selectOne()
                .from(TRACKED_CLANS)
                .where(TRACKED_CLANS.CLAN_TAG.eq(CLANS.TAG))
                .and(TRACKED_CLANS.STATUS.eq(status)));
    }

    private List<ClanView> clansByName(Condition condition) {
        return clans(condition).orderBy(CLANS.NAME, CLANS.TAG).fetch(JooqClanQueries::clan);
    }

    private SelectConditionStep<? extends Record> clans(Condition condition) {
        return dsl.select(
                        CLANS.TAG,
                        CLANS.NAME,
                        CLANS.BADGE_URL,
                        CLANS.UPDATED_AT,
                        MEMBER_COUNT,
                        TRACKED,
                        FORMERLY_TRACKED)
                .from(CLANS)
                .where(condition);
    }

    private static ClanView clan(Record row) {
        return new ClanView(
                new Tag(row.get(CLANS.TAG)),
                row.get(CLANS.NAME),
                row.get(CLANS.BADGE_URL),
                row.get(MEMBER_COUNT),
                row.get(TRACKED),
                row.get(FORMERLY_TRACKED),
                row.get(CLANS.UPDATED_AT).toInstant());
    }
}
