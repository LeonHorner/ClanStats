package app.clanstats.clangames.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_OBSERVATIONS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_RESULTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import app.clanstats.Fixtures;
import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.clans.ClanDirectory;
import app.clanstats.coc.Tag;
import app.clanstats.collector.CollectionCalendar;
import app.clanstats.collector.IncompleteSnapshotsException;
import app.clanstats.collector.PlayerSnapshotStored;
import app.clanstats.collector.TimeWindow;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.snapshots.SnapshotPartitions;
import app.clanstats.collector.snapshots.SnapshotStore;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.assertj.core.groups.Tuple;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(
        properties = {
            "clanstats.clan-games.events[0].start=2026-12-22T08:00:00Z",
            "clanstats.clan-games.events[0].end=2026-12-28T08:00:00Z",
            "clanstats.clan-games.events[0].points-cap=10000",
            "clanstats.clan-games.events[1].start=2027-01-22T08:00:00Z",
            "clanstats.clan-games.events[1].end=2027-01-28T08:00:00Z",
            "clanstats.clan-games.events[1].points-cap=4000",
            "clanstats.clan-games.targets[0].valid-from=2026-12-22T08:00:00Z",
            "clanstats.clan-games.targets[0].points=1000",
            "clanstats.clan-games.targets[0].town-halls[0].from-level=15",
            "clanstats.clan-games.targets[0].town-halls[0].points=4000",
            "clanstats.clan-games.targets[1].clan=2PQ0LY",
            "clanstats.clan-games.targets[1].valid-from=2027-01-22T08:00:00Z",
            "clanstats.clan-games.targets[1].points=2000"
        })
@Import(IntegrationTestConfiguration.class)
class ClanGamesIT {

    private static final Instant START = Instant.parse("2026-12-22T08:00:00Z");
    private static final Instant END = Instant.parse("2026-12-28T08:00:00Z");
    private static final Instant NEXT_START = Instant.parse("2027-01-22T08:00:00Z");
    private static final Instant SCHEDULED_START = Instant.parse("2027-02-22T08:00:00Z");
    private static final Tag PLAYER = new Tag("#8YJ2Q");

    @Autowired
    private ClanGamesProcessor processor;

    @Autowired
    private CollectionCalendar calendar;

    @Autowired
    private ClanDirectory directory;

    @Autowired
    private SnapshotStore snapshots;

    @Autowired
    private SnapshotPartitions partitions;

    @Autowired
    private DSLContext dsl;

    @Autowired
    private ClanGamesEvents startup;

    @Autowired
    private ClanGamesRepository repository;

    private long snapshotIds = 1;

    /** Stores the configured events and targets, as at startup. */
    @BeforeEach
    void storeConfiguration() {
        startup.run(new DefaultApplicationArguments());
    }

    private static Instant hours(Instant from, long hours) {
        return from.plus(Duration.ofHours(hours));
    }

    private static String playerWith(long gamesChampion) {
        return Fixtures.read("player.json").replace("\"value\": 152340", "\"value\": " + gamesChampion);
    }

    private PlayerSnapshotStored snapshot(Instant at, String payload) {
        return new PlayerSnapshotStored(snapshotIds++, PLAYER, at, payload);
    }

    private void observe(Instant at, long gamesChampion) {
        processor.process(snapshot(at, playerWith(gamesChampion)));
    }

    private void observe(Instant at, long gamesChampion, int townHallLevel) {
        processor.process(snapshot(
                at, playerWith(gamesChampion).replace("\"townHallLevel\": 16", "\"townHallLevel\": " + townHallLevel)));
    }

    private List<Record> results() {
        return List.copyOf(dsl.select(
                        CLAN_GAMES_EVENTS.POINTS_CAP,
                        CLAN_GAMES_RESULTS.BASELINE_VALUE,
                        CLAN_GAMES_RESULTS.LATEST_VALUE,
                        CLAN_GAMES_RESULTS.POINTS,
                        CLANS.TAG)
                .from(CLAN_GAMES_RESULTS)
                .join(CLAN_GAMES_EVENTS)
                .on(CLAN_GAMES_EVENTS.ID.eq(CLAN_GAMES_RESULTS.EVENT_ID))
                .join(CLANS)
                .on(CLANS.ID.eq(CLAN_GAMES_RESULTS.CLAN_ID))
                .orderBy(CLAN_GAMES_EVENTS.STARTS_AT)
                .fetch());
    }

    private List<Tuple> storedEvents() {
        return dsl
                .select(CLAN_GAMES_EVENTS.STARTS_AT, CLAN_GAMES_EVENTS.POINTS_CAP)
                .from(CLAN_GAMES_EVENTS)
                .orderBy(CLAN_GAMES_EVENTS.STARTS_AT)
                .fetch()
                .stream()
                .map(r -> tuple(r.value1().toInstant(), r.value2()))
                .toList();
    }

    @Test
    void configuredEvents_areStoredWithTheNextOneOfTheSchedule() {
        assertThat(storedEvents())
                .containsExactly(tuple(START, 10_000), tuple(NEXT_START, 4_000), tuple(SCHEDULED_START, 10_000));
    }

    @Test
    void nextScheduledEvent_isStoredOnce() {
        var stored = storedEvents();

        startup.storeNextEvent();

        assertThat(storedEvents()).isEqualTo(stored);
    }

    @Test
    void scheduledEvent_isReplacedByAConfiguredOneOfTheSameMonthWithItsBaselines() {
        dsl.update(CLAN_GAMES_EVENTS)
                .set(CLAN_GAMES_EVENTS.STARTS_AT, hours(NEXT_START, 24).atOffset(ZoneOffset.UTC))
                .where(CLAN_GAMES_EVENTS.STARTS_AT.eq(NEXT_START.atOffset(ZoneOffset.UTC)))
                .execute();
        observe(hours(NEXT_START, 23), 1_000);
        assertThat(results()).hasSize(1);

        startup.storeNextEvent();

        assertThat(storedEvents())
                .containsExactly(tuple(START, 10_000), tuple(NEXT_START, 4_000), tuple(SCHEDULED_START, 10_000));
        assertThat(results()).isEmpty();
    }

    @Test
    void playerFirstSeenDuringTheEvent_onlyGetsABaseline() {
        observe(hours(START, 30), 150_000);

        assertThat(results())
                .extracting(r -> r.get(CLAN_GAMES_RESULTS.BASELINE_VALUE), r -> r.get(CLAN_GAMES_RESULTS.POINTS))
                .containsExactly(tuple(150_000L, 0));
    }

    @Test
    void playerKnownFromAClanButFirstObservedDuringTheEvent_onlyGetsABaseline() {
        directory.playerId(PLAYER, "Leader Example", 16, hours(START, -48));

        observe(hours(START, 30), 150_000);

        assertThat(results()).extracting(r -> r.get(CLAN_GAMES_RESULTS.POINTS)).containsExactly(0);
    }

    @Test
    void gainsAfterABaselineBeforeTheStart_areCreditedToThePlayersClan() {
        observe(hours(START, -1), 1_000);
        observe(hours(START, 5), 3_500);

        assertThat(results())
                .extracting(r -> r.get(CLAN_GAMES_RESULTS.POINTS), r -> r.get(CLANS.TAG))
                .containsExactly(tuple(2_500, "#2PQ0LY"));
    }

    @Test
    void gains_areCappedPerEvent() {
        observe(hours(START, -1), 1_000);
        observe(hours(END, 1), 30_000);
        observe(hours(NEXT_START, -1), 30_000);
        observe(hours(NEXT_START, 1), 40_000);

        assertThat(results())
                .extracting(r -> r.get(CLAN_GAMES_EVENTS.POINTS_CAP), r -> r.get(CLAN_GAMES_RESULTS.POINTS))
                .containsExactly(tuple(10_000, 10_000), tuple(4_000, 4_000));
    }

    @Test
    void seasonRollover_creditsEachEventSeparately() {
        observe(hours(START, -2), 1_000);
        observe(hours(END, 2), 4_000);
        observe(hours(NEXT_START, -3), 4_000);
        observe(hours(NEXT_START, 20), 5_500);

        assertThat(results())
                .extracting(r -> r.get(CLAN_GAMES_RESULTS.BASELINE_VALUE), r -> r.get(CLAN_GAMES_RESULTS.POINTS))
                .containsExactly(tuple(1_000L, 3_000), tuple(4_000L, 1_500));
    }

    @Test
    void missingAchievementData_neverCountsAsZero() {
        observe(hours(START, -1), 1_000);
        processor.process(snapshot(hours(START, 2), "{\"tag\":\"#8YJ2Q\",\"name\":\"Leader Example\"}"));
        processor.process(snapshot(
                hours(START, 3), playerWith(0).replace("\"name\": \"Games Champion\"", "\"name\": \"Unknown\"")));

        observe(hours(START, 4), 1_700);

        assertThat(results())
                .extracting(r -> r.get(CLAN_GAMES_RESULTS.BASELINE_VALUE), r -> r.get(CLAN_GAMES_RESULTS.POINTS))
                .containsExactly(tuple(1_000L, 700));
    }

    private List<Long> observedValues() {
        return dsl.select(CLAN_GAMES_OBSERVATIONS.VALUE)
                .from(CLAN_GAMES_OBSERVATIONS)
                .orderBy(CLAN_GAMES_OBSERVATIONS.OBSERVED_AT)
                .fetch(r -> r.value1());
    }

    @Test
    void observationsDuringTheEvent_areStoredWhenTheValueChanges() {
        observe(hours(START, -1), 1_000);
        observe(hours(START, 2), 1_200);
        observe(hours(START, 3), 1_200);
        observe(hours(START, 5), 1_500);
        observe(hours(END, 1), 1_900);

        assertThat(observedValues()).containsExactly(1_200L, 1_500L, 1_900L);
    }

    @Test
    void anObservationArrivingLate_isStoredInItsPlace() {
        observe(hours(START, -1), 1_000);
        observe(hours(START, 5), 1_500);

        observe(hours(START, 2), 1_200);

        assertThat(observedValues()).containsExactly(1_200L, 1_500L);
    }

    @Test
    void inconsistentObservations_areNotStored() {
        observe(hours(START, 2), 1_500);

        observe(hours(START, 3), 1_400);

        assertThat(observedValues()).containsExactly(1_500L);
    }

    @Test
    void observationOutsideAllEvents_storesNothing() {
        observe(hours(START, -48), 1_000);

        assertThat(results()).isEmpty();
    }

    @Test
    void sameSnapshotTwice_changesNothing() {
        observe(hours(START, -1), 1_000);
        var snapshot = snapshot(hours(START, 5), playerWith(2_000));
        processor.process(snapshot);

        processor.process(snapshot);

        assertThat(results()).extracting(r -> r.get(CLAN_GAMES_RESULTS.POINTS)).containsExactly(1_000);
    }

    @Test
    void recompute_fromRawSnapshots_reproducesTheResults() {
        partitions.ensure(START);
        for (var observation : List.of(
                List.of(hours(START, -1), 1_000L), List.of(hours(START, 10), 2_200L), List.of(hours(END, 1), 2_900L))) {
            Instant at = (Instant) observation.get(0);
            String body = playerWith((Long) observation.get(1));
            snapshots.store("player", PLAYER, new ApiResponse.Success(200, body, at, null));
            processor.process(snapshot(at, body));
        }
        var incremental = results();
        var observed = observedValues();
        dsl.update(CLAN_GAMES_RESULTS).set(CLAN_GAMES_RESULTS.POINTS, 0).execute();
        dsl.deleteFrom(CLAN_GAMES_OBSERVATIONS).execute();

        long eventId = dsl.select(CLAN_GAMES_EVENTS.ID)
                .from(CLAN_GAMES_EVENTS)
                .where(CLAN_GAMES_EVENTS.STARTS_AT.eq(START.atOffset(ZoneOffset.UTC)))
                .fetchSingle()
                .value1();
        processor.recompute(eventId);

        assertThat(results()).isEqualTo(incremental);
        assertThat(observedValues()).isEqualTo(observed).containsExactly(2_200L, 2_900L);
        assertThat(incremental)
                .extracting(r -> r.get(CLAN_GAMES_RESULTS.POINTS))
                .containsExactly(1_900);
    }

    @Test
    void configuredTargets_areStoredWithTheirTownHallPoints() {
        assertThat(repository.targets())
                .extracting(stored -> stored.target())
                .containsExactly(
                        new ClanGamesTargets.Target(
                                null, START, 1_000, List.of(new ClanGamesTargets.TownHallPoints(15, 4_000))),
                        new ClanGamesTargets.Target(new Tag("#2PQ0LY"), NEXT_START, 2_000, List.of()));
    }

    @Test
    void targetAboveTheCapOfAnEvent_isRejectedAtStartup() {
        repository.insertTarget(new ClanGamesTargets.Target(null, NEXT_START, 4_001, List.of()));

        assertThatThrownBy(() -> startup.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("4001");
    }

    @Test
    void baselineTownHallLevel_isTheLevelAtTheBaselineObservation() {
        observe(hours(START, -1), 1_000, 15);
        observe(hours(START, 5), 2_000, 16);

        assertThat(dsl.select(CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL)
                        .from(CLAN_GAMES_RESULTS)
                        .fetch(r -> r.value1()))
                .containsExactly(15);
    }

    @Test
    void baselineTownHallLevel_followsAnEarlierBaselineObservedLater() {
        observe(hours(START, 5), 2_000, 16);
        observe(hours(START, -1), 1_000, 15);

        assertThat(dsl.select(CLAN_GAMES_RESULTS.BASELINE_TOWN_HALL_LEVEL)
                        .from(CLAN_GAMES_RESULTS)
                        .fetch(r -> r.value1()))
                .containsExactly(15);
    }

    @Test
    void calendar_reportsTheEventsAsIntensivePeriods() {
        assertThat(calendar.intensiveWindows(hours(START, -1), hours(START, 1)))
                .containsExactly(new TimeWindow(START, END));
        assertThat(calendar.intensiveWindows(hours(END, 1), hours(END, 2))).isEmpty();
    }

    @Test
    void recompute_withoutTheBaselineSnapshot_refusesAndKeepsTheResults() {
        partitions.ensure(START);
        processor.process(snapshot(hours(START, -1), playerWith(1_000)));
        String later = playerWith(2_200);
        snapshots.store("player", PLAYER, new ApiResponse.Success(200, later, hours(START, 10), null));
        processor.process(snapshot(hours(START, 10), later));
        var processed = results();
        long eventId = dsl.select(CLAN_GAMES_EVENTS.ID)
                .from(CLAN_GAMES_EVENTS)
                .where(CLAN_GAMES_EVENTS.STARTS_AT.eq(START.atOffset(ZoneOffset.UTC)))
                .fetchSingle()
                .value1();

        assertThatThrownBy(() -> processor.recompute(eventId)).isInstanceOf(IncompleteSnapshotsException.class);
        assertThat(results()).isEqualTo(processed).hasSize(1);
    }
}
