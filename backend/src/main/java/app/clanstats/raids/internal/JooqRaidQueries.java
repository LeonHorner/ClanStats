package app.clanstats.raids.internal;

import static app.clanstats.jooq.Tables.CAPITAL_RAID_MEMBERS;
import static app.clanstats.jooq.Tables.CAPITAL_RAID_WEEKENDS;
import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.jooq.impl.DSL.noCondition;

import app.clanstats.clans.MembershipHistory;
import app.clanstats.coc.Tag;
import app.clanstats.jooq.tables.records.CapitalRaidWeekendsRecord;
import app.clanstats.raids.RaidQueries;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Raid Weekends with their members. Members of the clan at the end of a weekend (or now, while it is
 * ongoing) who did not attack are listed with their attacks unused; if the clan's members were not
 * observed then, only the members who attacked are listed.
 */
@Component
@Transactional(readOnly = true)
class JooqRaidQueries implements RaidQueries {

    private final DSLContext dsl;
    private final MembershipHistory memberships;
    private final Clock clock;

    JooqRaidQueries(DSLContext dsl, MembershipHistory memberships, Clock clock) {
        this.dsl = dsl;
        this.memberships = memberships;
        this.clock = clock;
    }

    @Override
    public List<WeekendView> clanWeekends(Tag clanTag, int limit, @Nullable Instant startedBefore) {
        return weekends(clanTag, startedBefore(startedBefore), limit).stream()
                .map(weekend -> weekend(weekend, members(clanTag, weekend)))
                .toList();
    }

    @Override
    public Optional<WeekendDetailsView> weekend(Tag clanTag, Instant startTime) {
        return weekends(clanTag, CAPITAL_RAID_WEEKENDS.START_TIME.eq(startTime.atOffset(ZoneOffset.UTC)), 1).stream()
                .findFirst()
                .map(weekend -> {
                    var members = members(clanTag, weekend);
                    return new WeekendDetailsView(weekend(weekend, members), members);
                });
    }

    private List<CapitalRaidWeekendsRecord> weekends(Tag clanTag, Condition condition, int limit) {
        return dsl.select(CAPITAL_RAID_WEEKENDS.fields())
                .from(CAPITAL_RAID_WEEKENDS)
                .join(CLANS)
                .on(CLANS.ID.eq(CAPITAL_RAID_WEEKENDS.CLAN_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(condition)
                .orderBy(CAPITAL_RAID_WEEKENDS.START_TIME.desc())
                .limit(limit)
                .fetchInto(CAPITAL_RAID_WEEKENDS);
    }

    private List<MemberView> members(Tag clanTag, CapitalRaidWeekendsRecord weekend) {
        List<RaidWeekend.Member> attackers = dsl.selectFrom(CAPITAL_RAID_MEMBERS)
                .where(CAPITAL_RAID_MEMBERS.WEEKEND_ID.eq(weekend.getId()))
                .fetch(m -> new RaidWeekend.Member(
                        new Tag(m.getPlayerTag()),
                        m.getPlayerName(),
                        m.getAttacks(),
                        m.getAttackLimit(),
                        m.getBonusAttackLimit(),
                        m.getCapitalLoot()));
        Instant end = weekend.getEndTime().toInstant();
        Instant at = end.isBefore(clock.instant()) ? end : clock.instant();
        Set<Tag> clanMembers = memberships.membersAt(clanTag, at).orElse(Set.of());
        return RaidTotals.members(attackers, names(clanMembers));
    }

    private Map<Tag, String> names(Set<Tag> players) {
        Map<Tag, String> names = new LinkedHashMap<>();
        if (players.isEmpty()) {
            return names;
        }
        dsl.select(PLAYERS.TAG, PLAYERS.NAME)
                .from(PLAYERS)
                .where(PLAYERS.TAG.in(players.stream().map(Tag::value).toList()))
                .orderBy(PLAYERS.TAG)
                .forEach(r -> names.put(new Tag(r.value1()), r.value2()));
        return names;
    }

    private static WeekendView weekend(CapitalRaidWeekendsRecord weekend, List<MemberView> members) {
        return new WeekendView(
                weekend.getStartTime().toInstant(),
                weekend.getEndTime().toInstant(),
                weekend.getState(),
                weekend.getCapitalTotalLoot(),
                weekend.getRaidsCompleted(),
                weekend.getTotalAttacks(),
                weekend.getEnemyDistrictsDestroyed(),
                weekend.getOffensiveReward(),
                weekend.getDefensiveReward(),
                (int) members.stream().filter(member -> member.attacks() > 0).count(),
                RaidTotals.unusedAttacks(members));
    }

    private static Condition startedBefore(@Nullable Instant startedBefore) {
        return startedBefore == null
                ? noCondition()
                : CAPITAL_RAID_WEEKENDS.START_TIME.lt(startedBefore.atOffset(ZoneOffset.UTC));
    }
}
