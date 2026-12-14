package app.clanstats.donations.internal;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;
import static app.clanstats.jooq.Tables.DONATION_COUNTERS;
import static app.clanstats.jooq.Tables.DONATION_GAINS;
import static app.clanstats.jooq.Tables.DONATION_SEASONS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import app.clanstats.TestcontainersConfiguration;
import app.clanstats.coc.Tag;
import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.snapshots.SnapshotPartitions;
import app.clanstats.collector.snapshots.SnapshotStore;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Record5;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(properties = "management.server.port=0")
@Import(TestcontainersConfiguration.class)
class DonationsIT {

    private static final Tag CLAN = new Tag("#2PQ0LY");
    private static final String LEADER = "#8YJ2Q";
    private static final String MEMBER = "#9CUV";
    private static final Instant T0 = Instant.parse("2026-11-10T12:00:00Z");

    @Autowired
    private DonationProcessor processor;

    @Autowired
    private SnapshotStore snapshots;

    @Autowired
    private SnapshotPartitions partitions;

    @Autowired
    private DSLContext dsl;

    private long snapshotIds = 1;

    @BeforeEach
    void empty() {
        dsl.deleteFrom(DONATION_GAINS).execute();
        dsl.deleteFrom(DONATION_COUNTERS).execute();
        dsl.deleteFrom(DONATION_SEASONS).execute();
        dsl.deleteFrom(API_SNAPSHOTS).execute();
    }

    private record Member(String tag, int donated, int received) {}

    private static Member member(String tag, int donated, int received) {
        return new Member(tag, donated, received);
    }

    private static String clan(Member... members) {
        List<String> list = new ArrayList<>();
        for (Member member : members) {
            list.add("""
                    {"tag":"%s","name":"Example %s","role":"member","townHallLevel":15,
                     "donations":%d,"donationsReceived":%d}""".formatted(member.tag(), member.tag().substring(1), member.donated(), member.received()));
        }
        return """
                {"tag":"#2PQ0LY","name":"Example Clan","badgeUrls":{},"memberList":[%s]}""".formatted(String.join(",", list));
    }

    private static Instant minutes(long minutes) {
        return T0.plus(Duration.ofMinutes(minutes));
    }

    private void observe(Instant at, Member... members) {
        processor.process(new ClanSnapshotStored(snapshotIds++, CLAN, at, clan(members)));
    }

    private List<Record5<String, OffsetDateTime, OffsetDateTime, Integer, Integer>> gains() {
        return List.copyOf(dsl.select(
                        PLAYERS.TAG,
                        DONATION_GAINS.OBSERVED_FROM,
                        DONATION_GAINS.OBSERVED_TO,
                        DONATION_GAINS.DONATED,
                        DONATION_GAINS.RECEIVED)
                .from(DONATION_GAINS)
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(DONATION_GAINS.PLAYER_ID))
                .orderBy(DONATION_GAINS.OBSERVED_TO, PLAYERS.TAG)
                .fetch());
    }

    private List<Instant> seasons() {
        return dsl.select(DONATION_SEASONS.STARTED_AT)
                .from(DONATION_SEASONS)
                .orderBy(DONATION_SEASONS.STARTED_AT)
                .fetch(r -> r.value1().toInstant());
    }

    @Test
    void firstSnapshot_onlySetsTheBaselineAndStartsASeason() {
        observe(T0, member(LEADER, 500, 100));

        assertThat(gains()).isEmpty();
        assertThat(seasons()).containsExactly(T0);
    }

    @Test
    void gains_areStoredWithTheirInterval() {
        observe(T0, member(LEADER, 500, 100), member(MEMBER, 20, 0));
        observe(minutes(5), member(LEADER, 560, 100), member(MEMBER, 20, 30));

        assertThat(gains())
                .extracting(
                        r -> r.value1(),
                        r -> r.value2().toInstant(),
                        r -> r.value3().toInstant(),
                        r -> r.value4(),
                        r -> r.value5())
                .containsExactly(tuple(LEADER, T0, minutes(5), 60, 0), tuple(MEMBER, T0, minutes(5), 0, 30));
    }

    @Test
    void aShortVisitToAnotherClan_keepsTheDonationsBeforeAndCountsTheNewOnesFromZero() {
        observe(T0, member(LEADER, 500, 100), member(MEMBER, 20, 0));
        observe(minutes(5), member(MEMBER, 20, 0));
        observe(minutes(10), member(LEADER, 40, 10), member(MEMBER, 20, 0));

        assertThat(gains())
                .extracting(r -> r.value1(), r -> r.value4(), r -> r.value5())
                .containsExactly(tuple(LEADER, 40, 10));
        assertThat(seasons()).containsExactly(T0);
    }

    @Test
    void aClanWideReset_startsANewSeason() {
        observe(T0, member(LEADER, 500, 100), member(MEMBER, 300, 50));
        observe(minutes(5), member(LEADER, 10, 0), member(MEMBER, 0, 0));

        assertThat(gains()).extracting(r -> r.value1(), r -> r.value4()).containsExactly(tuple(LEADER, 10));
        assertThat(seasons()).containsExactly(T0, minutes(5));
    }

    @Test
    void olderOrRepeatedSnapshots_areIgnored() {
        observe(T0, member(LEADER, 500, 100));
        observe(minutes(10), member(LEADER, 600, 100));

        observe(minutes(5), member(LEADER, 550, 100));
        observe(minutes(10), member(LEADER, 600, 100));

        assertThat(gains()).extracting(r -> r.value4()).containsExactly(100);
    }

    @Test
    void membersWithoutCounters_keepTheirPreviousCounters() {
        observe(T0, member(LEADER, 500, 100));
        processor.process(new ClanSnapshotStored(snapshotIds++, CLAN, minutes(5), """
                {"tag":"#2PQ0LY","name":"Example Clan","memberList":[
                  {"tag":"#8YJ2Q","name":"Example","role":"member","townHallLevel":15}]}"""));
        observe(minutes(10), member(LEADER, 520, 100));

        assertThat(gains()).extracting(r -> r.value4()).containsExactly(20);
    }

    @Test
    void recompute_fromRawSnapshots_reproducesTheGains() {
        partitions.ensure(T0);
        List<String> bodies =
                List.of(clan(member(LEADER, 500, 100)), clan(member(LEADER, 560, 120)), clan(member(LEADER, 0, 0)));
        for (int i = 0; i < bodies.size(); i++) {
            Instant at = minutes(5L * i);
            snapshots.store("clan", CLAN, new ApiResponse.Success(200, bodies.get(i), at, null));
            processor.process(new ClanSnapshotStored(snapshotIds++, CLAN, at, bodies.get(i)));
        }
        var incremental = gains();
        var seasons = seasons();
        dsl.deleteFrom(DONATION_GAINS).execute();

        processor.recompute(CLAN);

        assertThat(gains()).isEqualTo(incremental).hasSize(1);
        assertThat(seasons()).isEqualTo(seasons).containsExactly(T0, minutes(10));
    }
}
