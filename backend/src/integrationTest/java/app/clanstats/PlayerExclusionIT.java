package app.clanstats;

import static app.clanstats.jooq.Tables.CAPITAL_RAID_MEMBERS;
import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.CLAN_WAR_ATTACKS;
import static app.clanstats.jooq.Tables.CLAN_WAR_PARTICIPANTS;
import static app.clanstats.jooq.Tables.DONATION_COUNTERS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static app.clanstats.jooq.Tables.WAR_ATTACKS;
import static app.clanstats.jooq.Tables.WAR_PARTICIPANTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import app.clanstats.coc.Tag;
import app.clanstats.collector.CapitalRaidsSnapshotStored;
import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.CurrentWarSnapshotStored;
import app.clanstats.collector.PlayerExcluded;
import java.time.Instant;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;

/** Every module deletes what it stored about a player once the player is excluded. */
@SpringBootTest
@Import(IntegrationTestConfiguration.class)
class PlayerExclusionIT {

    private static final Tag CLAN = new Tag("#2PQ0LY");
    /** Member, war attacker and Raid Weekend attacker in the fixtures. */
    private static final Tag ATTACKER = new Tag("#8YJ2Q");
    /** Member whom the opponent attacked in the war fixture. */
    private static final Tag DEFENDER = new Tag("#9CUV");

    private static final Instant MEMBERS_OBSERVED = Instant.parse("2026-12-01T12:00:00Z");
    private static final Instant FETCHED = Instant.parse("2026-12-13T18:00:00Z");

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private DSLContext dsl;

    private void publish(Object event) {
        transactions.executeWithoutResult(status -> events.publishEvent(event));
    }

    @BeforeEach
    void collectTheClan() {
        publish(new ClanSnapshotStored(1, CLAN, MEMBERS_OBSERVED, Fixtures.read("clan.json")));
        publish(new CurrentWarSnapshotStored(2, CLAN, FETCHED, Fixtures.read("currentwar-in-war.json")));
        publish(new CapitalRaidsSnapshotStored(3, CLAN, FETCHED, Fixtures.read("capitalraidseasons.json")));
    }

    @Test
    void exclusion_deletesThePlayerWithTheirMembershipsAndDonations() {
        publish(new PlayerExcluded(ATTACKER));

        assertThat(dsl.select(PLAYERS.TAG).from(PLAYERS).fetch(PLAYERS.TAG))
                .containsExactlyInAnyOrder("#9CUV", "#P2YLQ");
        assertThat(dsl.fetchCount(CLAN_MEMBERSHIPS)).isEqualTo(2);
        assertThat(dsl.fetchCount(DONATION_COUNTERS)).isEqualTo(2);
    }

    @Test
    void exclusion_deletesTheWarParticipantAndTheirAttacks() {
        publish(new PlayerExcluded(ATTACKER));

        assertThat(dsl.select(WAR_PARTICIPANTS.PLAYER_TAG)
                        .from(WAR_PARTICIPANTS)
                        .fetch(WAR_PARTICIPANTS.PLAYER_TAG))
                .containsExactlyInAnyOrder("#9CUV", "#QQ0GG", "#RRJJ");
        assertThat(dsl.select(WAR_ATTACKS.ATTACKER_TAG).from(WAR_ATTACKS).fetch(WAR_ATTACKS.ATTACKER_TAG))
                .containsExactly("#RRJJ");
    }

    @Test
    void exclusion_keepsAttacksAgainstThePlayerWithoutNamingThem() {
        publish(new PlayerExcluded(DEFENDER));

        assertThat(dsl.select(WAR_ATTACKS.ATTACKER_TAG, WAR_ATTACKS.DEFENDER_TAG, WAR_ATTACKS.STARS)
                        .from(WAR_ATTACKS)
                        .orderBy(WAR_ATTACKS.ATTACK_ORDER)
                        .fetch()
                        .map(row -> tuple(row.value1(), row.value2(), row.value3())))
                .containsExactly(tuple("#8YJ2Q", "#QQ0GG", 3), tuple("#RRJJ", Tag.REMOVED_PLAYER.value(), 2));
    }

    @Test
    void exclusion_deletesTheRaidWeekendMember() {
        publish(new PlayerExcluded(ATTACKER));

        assertThat(dsl.fetchCount(CAPITAL_RAID_MEMBERS.where(CAPITAL_RAID_MEMBERS.PLAYER_TAG.eq(ATTACKER.value()))))
                .isZero();
    }

    @Test
    void exclusion_twice_changesNothingMore() {
        publish(new PlayerExcluded(ATTACKER));
        publish(new PlayerExcluded(ATTACKER));

        assertThat(dsl.fetchCount(PLAYERS)).isEqualTo(2);
        assertThat(dsl.fetchCount(WAR_ATTACKS)).isOne();
    }

    @Test
    void exclusion_alsoCleansTheTablesThatTheWarsReplaced() {
        dsl.execute("""
                insert into clan_wars (clan_id, opponent_tag, opponent_name, state, team_size, attacks_per_member,
                                       preparation_start_time, start_time, end_time, clan_stars, clan_destruction,
                                       opponent_stars, opponent_destruction, updated_at)
                select id, '#YYLQ2', 'Opponent Clan', 'in_war', 2, 2, now(), now(), now(), 0, 0, 0, 0, now()
                from clans where tag = '#2PQ0LY'""");
        dsl.execute("""
                insert into clan_war_participants (war_id, side, player_tag, player_name, town_hall_level, map_position)
                select id, 'clan', '#8YJ2Q', 'Leader Example', 16, 1 from clan_wars""");
        dsl.execute("""
                insert into clan_war_attacks (war_id, side, attack_order, attacker_tag, defender_tag, stars,
                                              destruction_percentage)
                select id, 'clan', 1, '#8YJ2Q', '#QQ0GG', 3, 100 from clan_wars
                union all select id, 'opponent', 2, '#QQ0GG', '#8YJ2Q', 1, 50 from clan_wars""");

        publish(new PlayerExcluded(ATTACKER));

        assertThat(dsl.fetchCount(CLAN_WAR_PARTICIPANTS)).isZero();
        assertThat(dsl.select(CLAN_WAR_ATTACKS.ATTACKER_TAG, CLAN_WAR_ATTACKS.DEFENDER_TAG)
                        .from(CLAN_WAR_ATTACKS)
                        .fetch()
                        .map(row -> tuple(row.value1(), row.value2())))
                .containsExactly(tuple("#QQ0GG", Tag.REMOVED_PLAYER.value()));
    }
}
