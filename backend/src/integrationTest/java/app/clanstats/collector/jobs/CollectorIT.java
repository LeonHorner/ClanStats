package app.clanstats.collector.jobs;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;
import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.COLLECTOR_JOBS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static app.clanstats.jooq.Tables.TRACKED_CLANS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import app.clanstats.Fixtures;
import app.clanstats.TestcontainersConfiguration;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.cocapi.CocApi;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;

/**
 * The collector end to end with a fake API: the tracked clan from the configuration is fetched,
 * its members are fetched once each, and the clans module stores clan, players and memberships.
 */
@SpringBootTest(
        properties = {
            "clanstats.tracked-clans=2pq0ly",
            "clanstats.collector.idle-poll-interval=100ms",
            "management.server.port=0"
        })
@Import({TestcontainersConfiguration.class, CollectorIT.FakeApiConfiguration.class})
// The workers keep collecting while the context is open; closing it after this class keeps them from
// changing the shared database while other test classes run.
@DirtiesContext
class CollectorIT {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeApiConfiguration {

        @Bean
        CocApi fakeCocApi(Clock clock) {
            return new FakeCocApi()
                    .answerClan(tag -> new ApiResponse.Success(200, Fixtures.read("clan.json"), clock.instant(), null))
                    .answerPlayer(tag -> new ApiResponse.Success(
                            200, Fixtures.read("player.json").replace("#8YJ2Q", tag.value()), clock.instant(), null))
                    .answerCurrentWar(tag -> new ApiResponse.Success(
                            200, Fixtures.read("currentwar-not-in-war.json"), clock.instant(), null));
        }
    }

    @Autowired
    private DSLContext dsl;

    @Autowired
    private MeterRegistry meters;

    @Test
    void trackedClan_isCollectedWithItsMembers() {
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(dsl.selectFrom(TRACKED_CLANS).fetchSingle().getClanTag()).isEqualTo("#2PQ0LY");
            assertThat(dsl.fetchCount(CLAN_MEMBERSHIPS)).isEqualTo(3);
            assertThat(dsl.select(COLLECTOR_JOBS.TYPE).from(COLLECTOR_JOBS).fetch(COLLECTOR_JOBS.TYPE))
                    .containsExactlyInAnyOrder("clan", "current_war", "player", "player", "player");
            assertThat(dsl.fetchCount(API_SNAPSHOTS.where(API_SNAPSHOTS.RESOURCE.eq("player"))))
                    .isEqualTo(3);
            assertThat(dsl.select(PLAYERS.NAME).from(PLAYERS).fetch(PLAYERS.NAME))
                    .containsOnly("Leader Example");
        });
        assertThat(meters.get("clanstats.coc.api.responses")
                        .tag("outcome", "Success")
                        .counters())
                .isNotEmpty();
        assertThat(meters.get("clanstats.collector.job.lag").timers()).isNotEmpty();
        assertThat(meters.get("clanstats.collector.job.duration").timers()).isNotEmpty();
        assertThat(meters.get("clanstats.collector.jobs.due").gauges()).hasSize(3);
        assertThat(dsl.fetchCount(COLLECTOR_JOBS.where(COLLECTOR_JOBS.STATE.eq("running"))))
                .isZero();
    }
}
