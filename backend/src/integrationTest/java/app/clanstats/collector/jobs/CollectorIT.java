package app.clanstats.collector.jobs;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;
import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.COLLECTOR_JOBS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static app.clanstats.jooq.Tables.TRACKED_CLANS;
import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.MutableClock;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.cocapi.CocApi;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * The collector end to end with a fake API: the tracked clan from the configuration is fetched,
 * its members are fetched once each, and the clans module stores clan, players and memberships.
 */
@SpringBootTest(properties = "clanstats.tracked-clans=2pq0ly")
@Import({IntegrationTestConfiguration.class, CollectorIT.FakeApiConfiguration.class})
class CollectorIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeApiConfiguration {

        @Bean
        CocApi fakeCocApi(Clock clock) {
            return new FakeCocApi()
                    .answerClan(tag -> new ApiResponse.Success(200, Fixtures.read("clan.json"), clock.instant(), null))
                    .answerPlayer(tag -> new ApiResponse.Success(
                            200, Fixtures.read("player.json").replace("#8YJ2Q", tag.value()), clock.instant(), null))
                    .answerCurrentWar(tag -> new ApiResponse.Success(
                            200, Fixtures.read("currentwar-not-in-war.json"), clock.instant(), null))
                    .answerLeagueGroup(tag -> new ApiResponse.NotFound(clock.instant()))
                    .answerCapitalRaids(tag -> new ApiResponse.NotFound(clock.instant()));
        }
    }

    @Autowired
    private DSLContext dsl;

    @Autowired
    private MeterRegistry meters;

    @Autowired
    private ObjectProvider<ApplicationRunner> startupTasks;

    @Autowired
    private Collector collector;

    @Autowired
    private MutableClock clock;

    @Test
    void trackedClan_isCollectedWithItsMembers() throws Exception {
        for (ApplicationRunner task : startupTasks.orderedStream().toList()) {
            task.run(new DefaultApplicationArguments());
        }
        collector.registerTrackedClans();

        int jobs = collector.runDueJobs();
        collector.refreshMetrics();

        assertThat(jobs).isEqualTo(7);
        assertThat(dsl.selectFrom(TRACKED_CLANS).fetchSingle().getClanTag()).isEqualTo("#2PQ0LY");
        assertThat(dsl.fetchCount(CLAN_MEMBERSHIPS)).isEqualTo(3);
        assertThat(dsl.select(COLLECTOR_JOBS.TYPE).from(COLLECTOR_JOBS).fetch(COLLECTOR_JOBS.TYPE))
                .containsExactlyInAnyOrder(
                        "clan", "current_war", "league_group", "capital_raids", "player", "player", "player");
        assertThat(dsl.fetchCount(API_SNAPSHOTS.where(API_SNAPSHOTS.RESOURCE.eq("player"))))
                .isEqualTo(3);
        assertThat(dsl.select(PLAYERS.NAME).from(PLAYERS).fetch(PLAYERS.NAME)).containsOnly("Leader Example");
        assertThat(meters.get("clanstats.coc.api.responses")
                        .tag("outcome", "Success")
                        .counters())
                .isNotEmpty();
        assertThat(meters.get("clanstats.collector.job.lag").timers()).isNotEmpty();
        assertThat(meters.get("clanstats.collector.job.duration").timers()).isNotEmpty();
        assertThat(meters.get("clanstats.collector.jobs.due").gauges()).hasSize(6);
        assertThat(dsl.fetchCount(COLLECTOR_JOBS.where(COLLECTOR_JOBS.STATE.eq("running"))))
                .isZero();
    }

    @Test
    void refreshMetrics_reportsWhenEachTrackedClanWasLastCollected() throws Exception {
        for (ApplicationRunner task : startupTasks.orderedStream().toList()) {
            task.run(new DefaultApplicationArguments());
        }
        collector.registerTrackedClans();
        collector.runDueJobs();
        clock.advance(Duration.ofMinutes(10));

        collector.refreshMetrics();

        assertThat(meters.get("clanstats.collector.clan.last.collected")
                        .tag("clan", "#2PQ0LY")
                        .gauge()
                        .value())
                .isEqualTo((double) IntegrationTestConfiguration.NOW.getEpochSecond());
    }
}
