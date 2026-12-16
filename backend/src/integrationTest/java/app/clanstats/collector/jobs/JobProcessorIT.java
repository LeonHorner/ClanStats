package app.clanstats.collector.jobs;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;
import static app.clanstats.jooq.Tables.COLLECTOR_JOBS;
import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.coc.Tag;
import app.clanstats.collector.CapitalRaidsSnapshotStored;
import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.CurrentWarSnapshotStored;
import app.clanstats.collector.LeagueGroupSnapshotStored;
import app.clanstats.collector.LeagueWarSnapshotStored;
import app.clanstats.collector.PlayerSnapshotStored;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.snapshots.SnapshotConfiguration;
import app.clanstats.collector.snapshots.SnapshotPartitions;
import app.clanstats.collector.snapshots.SnapshotStore;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.jooq.DSLContext;
import org.jooq.Record3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jooq.test.autoconfigure.JooqTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.support.TransactionOperations;
import tools.jackson.databind.json.JsonMapper;

@JooqTest(properties = {"clanstats.snapshots.retention-months=12", "clanstats.snapshots.partitions-ahead=1"})
@Import({
    IntegrationTestConfiguration.class,
    JobQueue.class,
    SnapshotStore.class,
    SnapshotPartitions.class,
    SnapshotConfiguration.class
})
@RecordApplicationEvents
class JobProcessorIT {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private static final Duration LEASE = Duration.ofMinutes(10);
    private static final Tag CLAN = new Tag("#2PQ0LY");
    private static final Tag PLAYER = new Tag("#8YJ2Q");

    @Autowired
    private DSLContext dsl;

    @Autowired
    private JobQueue queue;

    @Autowired
    private SnapshotStore snapshots;

    @Autowired
    private SnapshotPartitions partitions;

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private ApplicationEvents events;

    private final FakeCocApi api = new FakeCocApi();
    private Set<Tag> excludedPlayers = Set.of();
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private JobProcessor processor;

    @BeforeEach
    void setUp() {
        partitions.ensure(NOW);
        var properties = TestProperties.defaults();
        processor = new JobProcessor(
                api,
                queue,
                snapshots,
                publisher,
                new SchedulingPolicy(properties, (from, to) -> List.of()),
                new RetryPolicy(properties),
                Clock.fixed(NOW, ZoneOffset.UTC),
                JsonMapper.builder().build(),
                TransactionOperations.withoutTransaction(),
                new CollectorMetrics(meters),
                () -> List.of(CLAN),
                () -> excludedPlayers);
    }

    private Job claim(JobType type, Tag target) {
        queue.request(type, List.of(target), NOW);
        return queue.claim(1, NOW, LEASE).getFirst();
    }

    private static ApiResponse.Success success(String fixture) {
        return new ApiResponse.Success(200, Fixtures.read(fixture), NOW, null);
    }

    private Record3<Integer, String, OffsetDateTime> jobRow(JobType type, Tag target) {
        return dsl.select(COLLECTOR_JOBS.ATTEMPTS, COLLECTOR_JOBS.STATE, COLLECTOR_JOBS.DUE_AT)
                .from(COLLECTOR_JOBS)
                .where(COLLECTOR_JOBS.TYPE.eq(type.value()).and(COLLECTOR_JOBS.TARGET.eq(target.value())))
                .fetchSingle();
    }

    @Test
    void clanJob_storesTheSnapshotRequestsItsMembersAndPublishesAnEvent() throws Exception {
        api.answerClan(tag -> success("clan.json"));

        processor.process(claim(JobType.CLAN, CLAN));

        long snapshotId =
                dsl.select(API_SNAPSHOTS.ID).from(API_SNAPSHOTS).fetchSingle().value1();
        assertThat(events.stream(ClanSnapshotStored.class)).singleElement().satisfies(event -> {
            assertThat(event.snapshotId()).isEqualTo(snapshotId);
            assertThat(event.clanTag()).isEqualTo(CLAN);
            assertThat(event.fetchedAt()).isEqualTo(NOW);
            assertThat(event.payload()).contains("Example Clan");
        });
        assertThat(dsl.select(COLLECTOR_JOBS.TARGET)
                        .from(COLLECTOR_JOBS)
                        .where(COLLECTOR_JOBS.TYPE.eq("player"))
                        .fetch(COLLECTOR_JOBS.TARGET))
                .containsExactlyInAnyOrder("#8YJ2Q", "#9CUV", "#P2YLQ");
        assertThat(jobRow(JobType.CLAN, CLAN).value3().toInstant()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void clanJob_leavesOutExcludedPlayers() throws Exception {
        excludedPlayers = Set.of(new Tag("#9CUV"));
        api.answerClan(tag -> success("clan.json"));

        processor.process(claim(JobType.CLAN, CLAN));

        String stored = dsl.select(API_SNAPSHOTS.PAYLOAD)
                .from(API_SNAPSHOTS)
                .fetchSingle()
                .value1()
                .data();
        assertThat(stored).contains("#8YJ2Q").doesNotContain("#9CUV");
        assertThat(events.stream(ClanSnapshotStored.class))
                .singleElement()
                .satisfies(
                        event -> assertThat(event.payload()).contains("#8YJ2Q").doesNotContain("#9CUV"));
        assertThat(dsl.select(COLLECTOR_JOBS.TARGET)
                        .from(COLLECTOR_JOBS)
                        .where(COLLECTOR_JOBS.TYPE.eq("player"))
                        .fetch(COLLECTOR_JOBS.TARGET))
                .containsExactlyInAnyOrder("#8YJ2Q", "#P2YLQ");
    }

    @Test
    void playerJob_publishesThePlayerSnapshotAndReschedules() throws Exception {
        api.answerPlayer(tag -> success("player.json"));

        processor.process(claim(JobType.PLAYER, PLAYER));

        assertThat(events.stream(PlayerSnapshotStored.class))
                .singleElement()
                .satisfies(event -> assertThat(event.playerTag()).isEqualTo(PLAYER));
        var row = jobRow(JobType.PLAYER, PLAYER);
        assertThat(row.value2()).isEqualTo("pending");
        assertThat(row.value3().toInstant()).isEqualTo(NOW.plus(Duration.ofHours(6)));
    }

    @Test
    void warJob_publishesTheWarSnapshotAndFollowsTheWarSchedule() throws Exception {
        api.answerCurrentWar(tag -> success("currentwar-in-war.json"));

        processor.process(claim(JobType.CURRENT_WAR, CLAN));

        assertThat(events.stream(CurrentWarSnapshotStored.class)).hasSize(1);
        assertThat(jobRow(JobType.CURRENT_WAR, CLAN).value3().toInstant()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
    }

    @Test
    void leagueGroupJob_requestsTheWarsOfAllRoundsAndFollowsTheLeague() throws Exception {
        api.answerLeagueGroup(tag -> success("leaguegroup.json"));

        processor.process(claim(JobType.LEAGUE_GROUP, CLAN));

        assertThat(events.stream(LeagueGroupSnapshotStored.class))
                .singleElement()
                .satisfies(event -> assertThat(event.clanTag()).isEqualTo(CLAN));
        assertThat(dsl.select(COLLECTOR_JOBS.TARGET)
                        .from(COLLECTOR_JOBS)
                        .where(COLLECTOR_JOBS.TYPE.eq("league_war"))
                        .fetch(COLLECTOR_JOBS.TARGET))
                .containsExactlyInAnyOrder("#2Y0JQ8", "#2Y0JQ9", "#2Y0JUC", "#2Y0JUV");
        assertThat(jobRow(JobType.LEAGUE_GROUP, CLAN).value3().toInstant()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void leagueGroupJob_ofAClanNotInTheLeague_isRetriedLater() throws Exception {
        api.answerLeagueGroup(tag -> new ApiResponse.NotFound(NOW));

        processor.process(claim(JobType.LEAGUE_GROUP, CLAN));

        assertThat(events.stream(LeagueGroupSnapshotStored.class)).isEmpty();
        assertThat(dsl.fetchCount(COLLECTOR_JOBS.where(COLLECTOR_JOBS.TYPE.eq("league_war"))))
                .isZero();
        assertThat(jobRow(JobType.LEAGUE_GROUP, CLAN).value3().toInstant()).isEqualTo(NOW.plus(Duration.ofHours(6)));
    }

    private static final Tag WAR_TAG = new Tag("#2Y0JQ8");

    @Test
    void capitalRaidsJob_publishesTheSnapshotAndFollowsTheOngoingWeekend() throws Exception {
        api.answerCapitalRaids(tag -> success("capitalraidseasons.json"));

        processor.process(claim(JobType.CAPITAL_RAIDS, CLAN));

        assertThat(events.stream(CapitalRaidsSnapshotStored.class))
                .singleElement()
                .satisfies(event -> assertThat(event.clanTag()).isEqualTo(CLAN));
        assertThat(jobRow(JobType.CAPITAL_RAIDS, CLAN).value3().toInstant()).isEqualTo(NOW.plus(Duration.ofHours(1)));
    }

    @Test
    void leagueWarJob_ofATrackedClanInProgress_followsTheWarSchedule() throws Exception {
        api.answerLeagueWar(tag -> new ApiResponse.Success(
                200,
                Fixtures.read("leaguewar.json")
                        .replace("warEnded", "inWar")
                        .replace("20261204T080000.000Z", "20261213T200000.000Z"),
                NOW,
                null));

        processor.process(claim(JobType.LEAGUE_WAR, WAR_TAG));

        assertThat(events.stream(LeagueWarSnapshotStored.class))
                .singleElement()
                .satisfies(event -> assertThat(event.warTag()).isEqualTo(WAR_TAG));
        assertThat(jobRow(JobType.LEAGUE_WAR, WAR_TAG).value3().toInstant())
                .isEqualTo(NOW.plus(Duration.ofMinutes(15)));
    }

    @Test
    void leagueWarJob_ofAnEndedWar_waitsUntilTheLeagueIsOver() throws Exception {
        api.answerLeagueWar(tag -> success("leaguewar.json"));

        processor.process(claim(JobType.LEAGUE_WAR, WAR_TAG));

        assertThat(events.stream(LeagueWarSnapshotStored.class)).hasSize(1);
        assertThat(jobRow(JobType.LEAGUE_WAR, WAR_TAG).value3().toInstant()).isEqualTo(NOW.plus(Duration.ofDays(10)));
    }

    @Test
    void leagueWarJob_withoutATrackedClan_waitsUntilTheLeagueIsOver() throws Exception {
        api.answerLeagueWar(tag -> new ApiResponse.Success(
                200,
                Fixtures.read("leaguewar.json").replace("warEnded", "inWar").replace("#2PQ0LY", "#YYLQ2"),
                NOW,
                null));

        processor.process(claim(JobType.LEAGUE_WAR, WAR_TAG));

        assertThat(jobRow(JobType.LEAGUE_WAR, WAR_TAG).value3().toInstant()).isEqualTo(NOW.plus(Duration.ofDays(10)));
    }

    @Test
    void notFound_isStoredWithoutEventAndRetriedLater() throws Exception {
        api.answerPlayer(tag -> new ApiResponse.NotFound(NOW));

        processor.process(claim(JobType.PLAYER, PLAYER));

        assertThat(dsl.select(API_SNAPSHOTS.STATUS_CODE)
                        .from(API_SNAPSHOTS)
                        .fetchSingle()
                        .value1())
                .isEqualTo(404);
        assertThat(events.stream(PlayerSnapshotStored.class)).isEmpty();
        var row = jobRow(JobType.PLAYER, PLAYER);
        assertThat(row.value1()).isEqualTo(1);
        assertThat(row.value3().toInstant()).isEqualTo(NOW.plus(Duration.ofHours(6)));
    }

    @Test
    void timeout_storesNothingAndRetriesWithBackoff() throws Exception {
        api.answerPlayer(tag -> new ApiResponse.Timeout());

        processor.process(claim(JobType.PLAYER, PLAYER));

        assertThat(dsl.fetchCount(API_SNAPSHOTS)).isZero();
        var row = jobRow(JobType.PLAYER, PLAYER);
        assertThat(row.value1()).isEqualTo(1);
        assertThat(row.value3().toInstant()).isEqualTo(NOW.plus(Duration.ofMinutes(1)));
    }

    @Test
    void successWithInvalidJson_isRetriedAsAFailure() throws Exception {
        api.answerPlayer(tag -> new ApiResponse.Success(200, "<html>", NOW, null));

        processor.process(claim(JobType.PLAYER, PLAYER));

        assertThat(dsl.fetchCount(API_SNAPSHOTS)).isZero();
        assertThat(events.stream(PlayerSnapshotStored.class)).isEmpty();
        assertThat(dsl.select(COLLECTOR_JOBS.LAST_ERROR)
                        .from(COLLECTOR_JOBS)
                        .fetchSingle()
                        .value1())
                .contains("invalid JSON");
    }

    @Test
    void responses_areCountedByOutcome() throws Exception {
        api.answerPlayer(tag -> new ApiResponse.Timeout());

        processor.process(claim(JobType.PLAYER, PLAYER));

        assertThat(meters.get("clanstats.coc.api.responses")
                        .tag("type", "player")
                        .tag("outcome", "Timeout")
                        .counter()
                        .count())
                .isEqualTo(1.0);
    }
}
