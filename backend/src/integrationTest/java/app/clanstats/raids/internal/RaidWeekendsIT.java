package app.clanstats.raids.internal;

import static app.clanstats.jooq.Tables.CAPITAL_RAID_WEEKENDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.clanstats.Fixtures;
import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.MutableClock;
import app.clanstats.coc.Tag;
import app.clanstats.collector.CapitalRaidsSnapshotStored;
import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.IncompleteSnapshotsException;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.snapshots.SnapshotPartitions;
import app.clanstats.collector.snapshots.SnapshotStore;
import app.clanstats.raids.RaidQueries;
import app.clanstats.raids.RaidQueries.MemberView;
import app.clanstats.raids.RaidQueries.WeekendView;
import java.time.Instant;
import java.util.List;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;

/** Raid Weekends from snapshots to the stored weekends and the members with their unused attacks. */
@SpringBootTest
@Import(IntegrationTestConfiguration.class)
class RaidWeekendsIT {

    private static final Tag CLAN = new Tag("#2PQ0LY");
    private static final Tag LEADER = new Tag("#8YJ2Q");
    private static final Tag CO_LEADER = new Tag("#9CUV");
    private static final Tag ELDER = new Tag("#P2YLQ");
    private static final Instant MEMBERS_OBSERVED = Instant.parse("2026-12-01T12:00:00Z");
    private static final Instant ENDED_START = Instant.parse("2026-12-04T07:00:00Z");
    private static final Instant ONGOING_START = Instant.parse("2026-12-11T07:00:00Z");
    private static final Instant FETCHED = Instant.parse("2026-12-13T12:00:00Z");

    @Autowired
    private RaidProcessor processor;

    @Autowired
    private RaidQueries queries;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private SnapshotStore snapshots;

    @Autowired
    private SnapshotPartitions partitions;

    @Autowired
    private MutableClock clock;

    @Autowired
    private DSLContext dsl;

    private long snapshotIds = 1000;

    /** Stores the clan with its three members, as the clans module does from a clan snapshot. */
    private void observeClan() {
        transactions.executeWithoutResult(status -> events.publishEvent(
                new ClanSnapshotStored(snapshotIds++, CLAN, MEMBERS_OBSERVED, Fixtures.read("clan.json"))));
    }

    private void observeRaids(Instant at, String body) {
        processor.process(new CapitalRaidsSnapshotStored(snapshotIds++, CLAN, at, body));
    }

    @Test
    void completeWeekend_storesTheTotalsAndRewards() {
        observeClan();

        observeRaids(FETCHED, Fixtures.read("capitalraidseasons.json"));

        var ended = queries.weekend(CLAN, ENDED_START).orElseThrow().weekend();
        assertThat(ended)
                .isEqualTo(new WeekendView(
                        ENDED_START,
                        Instant.parse("2026-12-07T07:00:00Z"),
                        "ended",
                        28_000,
                        2,
                        8,
                        9,
                        800,
                        300,
                        2,
                        3 + 5));
    }

    @Test
    void completeWeekend_listsEveryMemberWithUnusedAttacks() {
        observeClan();

        observeRaids(FETCHED, Fixtures.read("capitalraidseasons.json"));

        assertThat(queries.weekend(CLAN, ENDED_START).orElseThrow().members())
                .containsExactly(
                        new MemberView(LEADER, "Leader Example", 6, 6, 0, 25_000),
                        new MemberView(CO_LEADER, "Co-Leader Example", 2, 5, 3, 3_000),
                        new MemberView(ELDER, "Elder Example", 0, 5, 5, 0));
    }

    @Test
    void weekendInProgress_hasOpenAttacksAndNoRewards() {
        observeClan();
        clock.set(FETCHED);

        observeRaids(FETCHED, Fixtures.read("capitalraidseasons.json"));

        var ongoing = queries.weekend(CLAN, ONGOING_START).orElseThrow();
        assertThat(ongoing.weekend().state()).isEqualTo("ongoing");
        assertThat(ongoing.weekend().offensiveReward()).isNull();
        assertThat(ongoing.members())
                .extracting(MemberView::tag, MemberView::attacks, MemberView::unusedAttacks)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(LEADER, 3, 2),
                        org.assertj.core.groups.Tuple.tuple(CO_LEADER, 0, 5),
                        org.assertj.core.groups.Tuple.tuple(ELDER, 0, 5));
    }

    @Test
    void weekends_areListedNewestFirst() {
        observeClan();
        observeRaids(FETCHED, Fixtures.read("capitalraidseasons.json"));

        assertThat(queries.clanWeekends(CLAN, 10, null))
                .extracting(WeekendView::startTime)
                .containsExactly(ONGOING_START, ENDED_START);
        assertThat(queries.clanWeekends(CLAN, 10, ONGOING_START))
                .extracting(WeekendView::startTime)
                .containsExactly(ENDED_START);
    }

    @Test
    void membersOfAClanNotObservedThen_areOnlyTheAttackers() {
        observeClan();
        observeRaids(
                FETCHED,
                Fixtures.read("capitalraidseasons.json")
                        .replace("20261204T070000.000Z", "20261104T070000.000Z")
                        .replace("20261207T070000.000Z", "20261107T070000.000Z"));

        assertThat(queries.weekend(CLAN, Instant.parse("2026-11-04T07:00:00Z"))
                        .orElseThrow()
                        .members())
                .extracting(MemberView::tag)
                .containsExactly(LEADER, CO_LEADER);
    }

    @Test
    void snapshotOfAnUnknownClan_storesNothing() {
        observeRaids(FETCHED, Fixtures.read("capitalraidseasons.json"));

        assertThat(dsl.fetchCount(CAPITAL_RAID_WEEKENDS)).isZero();
    }

    @Test
    void olderSnapshot_doesNotOverwriteTheFinalState() {
        observeClan();
        observeRaids(FETCHED, Fixtures.read("capitalraidseasons.json"));

        observeRaids(
                FETCHED.minusSeconds(86_400 * 7),
                Fixtures.read("capitalraidseasons.json").replace("\"ended\"", "\"ongoing\""));

        assertThat(queries.weekend(CLAN, ENDED_START).orElseThrow().weekend().state())
                .isEqualTo("ended");
    }

    @Test
    void recompute_fromRawSnapshots_reproducesTheWeekends() {
        observeClan();
        partitions.ensure(FETCHED);
        snapshots.store(
                "capital_raids",
                CLAN,
                new ApiResponse.Success(200, Fixtures.read("capitalraidseasons.json"), FETCHED, null));
        observeRaids(FETCHED, Fixtures.read("capitalraidseasons.json"));
        List<WeekendView> processed = queries.clanWeekends(CLAN, 10, null);
        dsl.update(CAPITAL_RAID_WEEKENDS)
                .set(CAPITAL_RAID_WEEKENDS.CAPITAL_TOTAL_LOOT, 0)
                .execute();

        processor.recompute(CLAN);

        assertThat(queries.clanWeekends(CLAN, 10, null)).isEqualTo(processed).hasSize(2);
    }

    @Test
    void recompute_ofWeekendsWithoutStoredSnapshots_refusesAndKeepsThem() {
        observeClan();
        observeRaids(FETCHED, Fixtures.read("capitalraidseasons.json"));
        List<WeekendView> processed = queries.clanWeekends(CLAN, 10, null);

        assertThatThrownBy(() -> processor.recompute(CLAN)).isInstanceOf(IncompleteSnapshotsException.class);
        assertThat(queries.clanWeekends(CLAN, 10, null)).isEqualTo(processed).hasSize(2);
    }
}
