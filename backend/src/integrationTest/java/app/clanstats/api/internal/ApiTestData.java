package app.clanstats.api.internal;

import static app.clanstats.jooq.Tables.CAPITAL_RAID_MEMBERS;
import static app.clanstats.jooq.Tables.CAPITAL_RAID_WEEKENDS;
import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_OBSERVATIONS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_RESULTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_TARGETS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_TARGET_TOWN_HALLS;
import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_GROUPS;
import static app.clanstats.jooq.Tables.DONATION_GAINS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static app.clanstats.jooq.Tables.TRACKED_CLANS;
import static app.clanstats.jooq.Tables.WARS;
import static app.clanstats.jooq.Tables.WAR_ATTACKS;
import static app.clanstats.jooq.Tables.WAR_PARTICIPANTS;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.jooq.DSLContext;
import org.jspecify.annotations.Nullable;

/**
 * Synthetic statistics for API tests: one tracked clan with two current members and one former
 * member, another clan, two Clan Games events and two wars.
 */
final class ApiTestData {

    static final String CLAN = "#2PQ0LY";
    static final String OTHER_CLAN = "#YYLQ2";
    static final String LEADER = "#8YJ2Q";
    static final String CO_LEADER = "#9CUV";
    static final String FORMER = "#P2YLQ";
    static final Instant NOVEMBER_GAMES = Instant.parse("2026-11-22T08:00:00Z");
    static final Instant DECEMBER_GAMES = Instant.parse("2026-12-22T08:00:00Z");
    static final Instant ENDED_WAR = Instant.parse("2026-12-01T12:00:00Z");
    static final Instant CURRENT_WAR = Instant.parse("2026-12-12T12:00:00Z");
    static final Instant RAID_WEEKEND = Instant.parse("2026-12-18T07:00:00Z");
    static final Instant LEAGUE_WAR = Instant.parse("2026-11-03T08:00:00Z");
    static final Instant UPDATED = Instant.parse("2026-12-13T12:00:00Z");

    private final DSLContext dsl;

    ApiTestData(DSLContext dsl) {
        this.dsl = dsl;
    }

    void seed() {
        dsl.insertInto(TRACKED_CLANS)
                .set(TRACKED_CLANS.CLAN_TAG, CLAN)
                .set(TRACKED_CLANS.STATUS, "active")
                .set(TRACKED_CLANS.ADDED_AT, utc(UPDATED.minusSeconds(86_400 * 60)))
                .execute();
        long clan = clan(CLAN, "Example Clan", "https://example.test/badges/200/example.png");
        long other = clan(OTHER_CLAN, "Other Clan", null);
        long leader = player(LEADER, "Leader Example", 16);
        long coLeader = player(CO_LEADER, "Co-Leader Example", 15);
        long former = player(FORMER, "Former Member", 12);
        membership(clan, leader, "leader", Instant.parse("2026-10-01T00:00:00Z"), null);
        membership(clan, coLeader, "co_leader", Instant.parse("2026-10-02T00:00:00Z"), null);
        membership(
                clan, former, "member", Instant.parse("2026-10-03T00:00:00Z"), Instant.parse("2026-12-25T00:00:00Z"));
        membership(other, former, "member", Instant.parse("2026-12-25T00:00:00Z"), null);

        long november = event(NOVEMBER_GAMES, 10_000);
        long december = event(DECEMBER_GAMES, 4_000);
        result(november, leader, clan, 10_000);
        result(november, coLeader, clan, 2_500);
        result(december, leader, clan, 4_000);
        result(december, former, clan, 0);

        long ended = war(ENDED_WAR, "ended", "clan_1", 5, "83.500", 4, "60.000");
        participant(ended, CLAN, LEADER, "Leader Example", 16, 1);
        participant(ended, CLAN, CO_LEADER, "Co-Leader Example", 15, 2);
        participant(ended, OTHER_CLAN, "#QQ0GG", "Opponent One", 15, 1);
        attack(ended, CLAN, 1, LEADER, "#QQ0GG", 3, "100", 120);
        attack(ended, OTHER_CLAN, 2, "#QQ0GG", CO_LEADER, 2, "75", null);
        war(CURRENT_WAR, "in_war", null, 1, "20.000", 0, "0.000");
    }

    /** Adds a clan that was tracked until its tracking was switched off. */
    void formerClan(String tag, String name) {
        clan(tag, name, null);
        formerlyTracked(tag);
    }

    /** Marks a clan as formerly tracked; its data may never have been collected. */
    void formerlyTracked(String tag) {
        dsl.insertInto(TRACKED_CLANS)
                .set(TRACKED_CLANS.CLAN_TAG, tag)
                .set(TRACKED_CLANS.STATUS, "inactive")
                .set(TRACKED_CLANS.ADDED_AT, utc(UPDATED))
                .execute();
    }

    /** Ends every membership of a player. */
    void leaveAllClans(String tag) {
        dsl.update(CLAN_MEMBERSHIPS)
                .set(CLAN_MEMBERSHIPS.LEFT_AT, CLAN_MEMBERSHIPS.JOINED_AT.plus(1))
                .where(CLAN_MEMBERSHIPS.LEFT_AT.isNull())
                .and(CLAN_MEMBERSHIPS.PLAYER_ID.eq(
                        dsl.select(PLAYERS.ID).from(PLAYERS).where(PLAYERS.TAG.eq(tag))))
                .execute();
    }

    private long clan(String tag, String name, @Nullable String badge) {
        return dsl.insertInto(CLANS)
                .set(CLANS.TAG, tag)
                .set(CLANS.NAME, name)
                .set(CLANS.BADGE_URL, badge)
                .set(CLANS.UPDATED_AT, utc(UPDATED))
                .returning()
                .fetchSingle()
                .getId();
    }

    private long player(String tag, String name, int townHall) {
        return dsl.insertInto(PLAYERS)
                .set(PLAYERS.TAG, tag)
                .set(PLAYERS.NAME, name)
                .set(PLAYERS.TOWN_HALL_LEVEL, townHall)
                .set(PLAYERS.UPDATED_AT, utc(UPDATED))
                .returning()
                .fetchSingle()
                .getId();
    }

    /** Adds a target of the clan (or the default if null) with points from a Town Hall level. */
    void target(@Nullable String clan, Instant validFrom, int points, int fromTownHall, int townHallPoints) {
        long id = dsl.insertInto(CLAN_GAMES_TARGETS)
                .set(CLAN_GAMES_TARGETS.CLAN_TAG, clan)
                .set(CLAN_GAMES_TARGETS.VALID_FROM, utc(validFrom))
                .set(CLAN_GAMES_TARGETS.POINTS, points)
                .returning()
                .fetchSingle()
                .getId();
        dsl.insertInto(CLAN_GAMES_TARGET_TOWN_HALLS)
                .set(CLAN_GAMES_TARGET_TOWN_HALLS.TARGET_ID, id)
                .set(CLAN_GAMES_TARGET_TOWN_HALLS.FROM_LEVEL, fromTownHall)
                .set(CLAN_GAMES_TARGET_TOWN_HALLS.POINTS, townHallPoints)
                .execute();
    }

    /** Adds a donation gain of the player in the clan, observed at {@code at}. */
    void donation(String clanTag, String playerTag, Instant at, int donated, int received) {
        dsl.insertInto(DONATION_GAINS)
                .set(DONATION_GAINS.CLAN_ID, dsl.select(CLANS.ID).from(CLANS).where(CLANS.TAG.eq(clanTag)))
                .set(
                        DONATION_GAINS.PLAYER_ID,
                        dsl.select(PLAYERS.ID).from(PLAYERS).where(PLAYERS.TAG.eq(playerTag)))
                .set(DONATION_GAINS.OBSERVED_FROM, utc(at.minusSeconds(300)))
                .set(DONATION_GAINS.OBSERVED_TO, utc(at))
                .set(DONATION_GAINS.DONATED, donated)
                .set(DONATION_GAINS.RECEIVED, received)
                .execute();
    }

    /** Adds an observation of the player's counter, {@code gained} points above the seeded baseline. */
    void observation(String playerTag, Instant eventStart, long hoursAfterStart, long gained) {
        dsl.insertInto(CLAN_GAMES_OBSERVATIONS)
                .set(
                        CLAN_GAMES_OBSERVATIONS.EVENT_ID,
                        dsl.select(CLAN_GAMES_EVENTS.ID)
                                .from(CLAN_GAMES_EVENTS)
                                .where(CLAN_GAMES_EVENTS.STARTS_AT.eq(utc(eventStart))))
                .set(
                        CLAN_GAMES_OBSERVATIONS.PLAYER_ID,
                        dsl.select(PLAYERS.ID).from(PLAYERS).where(PLAYERS.TAG.eq(playerTag)))
                .set(CLAN_GAMES_OBSERVATIONS.OBSERVED_AT, utc(eventStart.plusSeconds(hoursAfterStart * 3_600)))
                .set(CLAN_GAMES_OBSERVATIONS.VALUE, 100_000L + gained)
                .execute();
    }

    /** Sets the Town Hall level at the baseline of every result of the player. */
    void baselineTownHall(String playerTag, int level) {
        dsl.update(CLAN_GAMES_RESULTS)
                .set(CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL, level)
                .where(CLAN_GAMES_RESULTS.PLAYER_ID.eq(
                        dsl.select(PLAYERS.ID).from(PLAYERS).where(PLAYERS.TAG.eq(playerTag))))
                .execute();
    }

    /** Adds a player who joined the clan one day after the event started, with a result in it. */
    void lateMember(String playerTag, Instant eventStart, int points) {
        long clan = dsl.select(CLANS.ID)
                .from(CLANS)
                .where(CLANS.TAG.eq(CLAN))
                .fetchSingle()
                .value1();
        long event = dsl.select(CLAN_GAMES_EVENTS.ID)
                .from(CLAN_GAMES_EVENTS)
                .where(CLAN_GAMES_EVENTS.STARTS_AT.eq(utc(eventStart)))
                .fetchSingle()
                .value1();
        long player = player(playerTag, "Late Member", 14);
        membership(clan, player, "member", eventStart.plusSeconds(86_400), null);
        result(event, player, clan, points);
    }

    private void membership(long clan, long player, String role, Instant joined, @Nullable Instant left) {
        dsl.insertInto(CLAN_MEMBERSHIPS)
                .set(CLAN_MEMBERSHIPS.CLAN_ID, clan)
                .set(CLAN_MEMBERSHIPS.PLAYER_ID, player)
                .set(CLAN_MEMBERSHIPS.ROLE, role)
                .set(CLAN_MEMBERSHIPS.JOINED_AT, utc(joined))
                .set(CLAN_MEMBERSHIPS.LEFT_AT, left == null ? null : utc(left))
                .execute();
    }

    private long event(Instant start, int cap) {
        return dsl.insertInto(CLAN_GAMES_EVENTS)
                .set(CLAN_GAMES_EVENTS.STARTS_AT, utc(start))
                .set(CLAN_GAMES_EVENTS.ENDS_AT, utc(start.plusSeconds(6 * 86_400)))
                .set(CLAN_GAMES_EVENTS.POINTS_CAP, cap)
                .returning()
                .fetchSingle()
                .getId();
    }

    private void result(long event, long player, long clan, int points) {
        Instant start = dsl.selectFrom(CLAN_GAMES_EVENTS)
                .where(CLAN_GAMES_EVENTS.ID.eq(event))
                .fetchSingle()
                .getStartsAt()
                .toInstant();
        dsl.insertInto(CLAN_GAMES_RESULTS)
                .set(CLAN_GAMES_RESULTS.EVENT_ID, event)
                .set(CLAN_GAMES_RESULTS.PLAYER_ID, player)
                .set(CLAN_GAMES_RESULTS.CLAN_ID, clan)
                .set(CLAN_GAMES_RESULTS.BASELINE_VALUE, 100_000L)
                .set(CLAN_GAMES_RESULTS.BASELINE_OBSERVED_AT, utc(start.minusSeconds(300)))
                .set(CLAN_GAMES_RESULTS.LATEST_VALUE, 100_000L + points)
                .set(CLAN_GAMES_RESULTS.LATEST_OBSERVED_AT, utc(start.plusSeconds(86_400)))
                .set(CLAN_GAMES_RESULTS.POINTS, points)
                .execute();
    }

    /** An ended Raid Weekend of the clan in which only the leader attacked. */
    void raidWeekend() {
        long clan = dsl.select(CLANS.ID)
                .from(CLANS)
                .where(CLANS.TAG.eq(CLAN))
                .fetchSingle()
                .value1();
        long weekend = dsl.insertInto(CAPITAL_RAID_WEEKENDS)
                .set(CAPITAL_RAID_WEEKENDS.CLAN_ID, clan)
                .set(CAPITAL_RAID_WEEKENDS.START_TIME, utc(RAID_WEEKEND))
                .set(CAPITAL_RAID_WEEKENDS.END_TIME, utc(RAID_WEEKEND.plusSeconds(3 * 86_400)))
                .set(CAPITAL_RAID_WEEKENDS.STATE, "ended")
                .set(CAPITAL_RAID_WEEKENDS.CAPITAL_TOTAL_LOOT, 20_000)
                .set(CAPITAL_RAID_WEEKENDS.RAIDS_COMPLETED, 1)
                .set(CAPITAL_RAID_WEEKENDS.TOTAL_ATTACKS, 5)
                .set(CAPITAL_RAID_WEEKENDS.ENEMY_DISTRICTS_DESTROYED, 6)
                .set(CAPITAL_RAID_WEEKENDS.OFFENSIVE_REWARD, 500)
                .set(CAPITAL_RAID_WEEKENDS.DEFENSIVE_REWARD, 200)
                .set(CAPITAL_RAID_WEEKENDS.UPDATED_AT, utc(RAID_WEEKEND.plusSeconds(3 * 86_400)))
                .returning()
                .fetchSingle()
                .getId();
        dsl.insertInto(CAPITAL_RAID_MEMBERS)
                .set(CAPITAL_RAID_MEMBERS.WEEKEND_ID, weekend)
                .set(CAPITAL_RAID_MEMBERS.PLAYER_TAG, LEADER)
                .set(CAPITAL_RAID_MEMBERS.PLAYER_NAME, "Leader Example")
                .set(CAPITAL_RAID_MEMBERS.ATTACKS, 5)
                .set(CAPITAL_RAID_MEMBERS.ATTACK_LIMIT, 5)
                .set(CAPITAL_RAID_MEMBERS.BONUS_ATTACK_LIMIT, 1)
                .set(CAPITAL_RAID_MEMBERS.CAPITAL_LOOT, 20_000)
                .execute();
    }

    /** A November Clan War League season of the clan with one ended war in round 1. */
    void leagueSeason() {
        long clan = dsl.select(CLANS.ID)
                .from(CLANS)
                .where(CLANS.TAG.eq(CLAN))
                .fetchSingle()
                .value1();
        dsl.insertInto(CLAN_WAR_LEAGUE_GROUPS)
                .set(CLAN_WAR_LEAGUE_GROUPS.CLAN_ID, clan)
                .set(CLAN_WAR_LEAGUE_GROUPS.SEASON, "2026-11")
                .set(CLAN_WAR_LEAGUE_GROUPS.STATE, "ended")
                .set(CLAN_WAR_LEAGUE_GROUPS.UPDATED_AT, utc(UPDATED))
                .execute();
        long war = war(LEAGUE_WAR, "ended", "clan_1", 3, "50.5", 2, "40");
        dsl.update(WARS)
                .set(WARS.ATTACKS_PER_MEMBER, 1)
                .set(WARS.LEAGUE_SEASON, "2026-11")
                .set(WARS.LEAGUE_ROUND, 1)
                .set(WARS.WAR_TAG, "#2Y0JQ8")
                .where(WARS.ID.eq(war))
                .execute();
        participant(war, CLAN, LEADER, "Leader Example", 16, 1);
        participant(war, CLAN, CO_LEADER, "Co-Leader Example", 15, 2);
        attack(war, CLAN, 1, LEADER, "#QQ0GG", 3, "100", 95);
    }

    private long war(
            Instant preparation,
            String state,
            @Nullable String winner,
            int stars,
            String destruction,
            int opponentStars,
            String opponentDestruction) {
        return dsl.insertInto(WARS)
                .set(WARS.CLAN_1_TAG, CLAN)
                .set(WARS.CLAN_1_NAME, "Example Clan at the time")
                .set(WARS.CLAN_2_TAG, OTHER_CLAN)
                .set(WARS.CLAN_2_NAME, "Other Clan")
                .set(WARS.STATE, state)
                .set(WARS.TEAM_SIZE, 15)
                .set(WARS.ATTACKS_PER_MEMBER, 2)
                .set(WARS.PREPARATION_START_TIME, utc(preparation))
                .set(WARS.START_TIME, utc(preparation.plusSeconds(86_400)))
                .set(WARS.END_TIME, utc(preparation.plusSeconds(2 * 86_400)))
                .set(WARS.CLAN_1_STARS, stars)
                .set(WARS.CLAN_1_DESTRUCTION, new BigDecimal(destruction))
                .set(WARS.CLAN_2_STARS, opponentStars)
                .set(WARS.CLAN_2_DESTRUCTION, new BigDecimal(opponentDestruction))
                .set(WARS.WINNER, winner)
                .set(WARS.UPDATED_AT, utc(UPDATED))
                .returning()
                .fetchSingle()
                .getId();
    }

    private void participant(long war, String clan, String tag, String name, int townHall, int position) {
        dsl.insertInto(WAR_PARTICIPANTS)
                .set(WAR_PARTICIPANTS.WAR_ID, war)
                .set(WAR_PARTICIPANTS.CLAN_TAG, clan)
                .set(WAR_PARTICIPANTS.PLAYER_TAG, tag)
                .set(WAR_PARTICIPANTS.PLAYER_NAME, name)
                .set(WAR_PARTICIPANTS.TOWN_HALL_LEVEL, townHall)
                .set(WAR_PARTICIPANTS.MAP_POSITION, position)
                .execute();
    }

    private void attack(
            long war,
            String clan,
            int order,
            String attacker,
            String defender,
            int stars,
            String destruction,
            @Nullable Integer duration) {
        dsl.insertInto(WAR_ATTACKS)
                .set(WAR_ATTACKS.WAR_ID, war)
                .set(WAR_ATTACKS.CLAN_TAG, clan)
                .set(WAR_ATTACKS.ATTACK_ORDER, order)
                .set(WAR_ATTACKS.ATTACKER_TAG, attacker)
                .set(WAR_ATTACKS.DEFENDER_TAG, defender)
                .set(WAR_ATTACKS.STARS, stars)
                .set(WAR_ATTACKS.DESTRUCTION_PERCENTAGE, new BigDecimal(destruction))
                .set(WAR_ATTACKS.DURATION_SECONDS, duration)
                .execute();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
