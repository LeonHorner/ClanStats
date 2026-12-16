package app.clanstats.collector.exclusions;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;
import static app.clanstats.jooq.Tables.COLLECTOR_JOBS;
import static app.clanstats.jooq.Tables.EXCLUDED_PLAYERS;
import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.coc.Tag;
import app.clanstats.collector.PlayerExcluded;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.snapshots.SnapshotConfiguration;
import app.clanstats.collector.snapshots.SnapshotPartitions;
import app.clanstats.collector.snapshots.SnapshotStore;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.jooq.DSLContext;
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
    ExclusionRepository.class,
    SnapshotStore.class,
    SnapshotPartitions.class,
    SnapshotConfiguration.class
})
@RecordApplicationEvents
class PlayerExclusionsIT {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private static final Tag CLAN = new Tag("#2PQ0LY");
    private static final Tag EXCLUDED = new Tag("#P2Y");
    private static final Tag MEMBER = new Tag("#P2YL");

    @Autowired
    private DSLContext dsl;

    @Autowired
    private ExclusionRepository repository;

    @Autowired
    private SnapshotStore snapshots;

    @Autowired
    private SnapshotPartitions partitions;

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private ApplicationEvents events;

    @BeforeEach
    void setUp() {
        partitions.ensure(NOW);
    }

    private PlayerExclusions exclusions(String... configured) {
        return new PlayerExclusions(
                repository,
                new ExclusionProperties(List.of(configured)),
                publisher,
                TransactionOperations.withoutTransaction(),
                JsonMapper.builder().build(),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private long store(String resource, Tag tag, String body) {
        return snapshots.store(resource, tag, new ApiResponse.Success(200, body.replace('\'', '"'), NOW, null));
    }

    private String payload(long id) {
        return dsl.select(API_SNAPSHOTS.PAYLOAD)
                .from(API_SNAPSHOTS)
                .where(API_SNAPSHOTS.ID.eq(id))
                .fetchSingle()
                .value1()
                .data();
    }

    private void requestPlayerJob(Tag tag) {
        dsl.insertInto(COLLECTOR_JOBS)
                .set(COLLECTOR_JOBS.TYPE, "player")
                .set(COLLECTOR_JOBS.TARGET, tag.value())
                .set(COLLECTOR_JOBS.PRIORITY, 0)
                .set(COLLECTOR_JOBS.DUE_AT, NOW.atOffset(ZoneOffset.UTC))
                .set(COLLECTOR_JOBS.LAST_REQUESTED_AT, NOW.atOffset(ZoneOffset.UTC))
                .execute();
    }

    private List<String> playerJobs() {
        return dsl.select(COLLECTOR_JOBS.TARGET)
                .from(COLLECTOR_JOBS)
                .where(COLLECTOR_JOBS.TYPE.eq("player"))
                .fetch(COLLECTOR_JOBS.TARGET);
    }

    @Test
    void synchronize_deletesTheResponsesAndJobOfANewlyExcludedPlayer() {
        store("player", EXCLUDED, "{'tag':'#P2Y'}");
        long member = store("player", MEMBER, "{'tag':'#P2YL'}");
        requestPlayerJob(EXCLUDED);
        requestPlayerJob(MEMBER);

        exclusions("#P2Y").synchronize();

        assertThat(dsl.select(API_SNAPSHOTS.ID).from(API_SNAPSHOTS).fetch(API_SNAPSHOTS.ID))
                .containsExactly(member);
        assertThat(playerJobs()).containsExactly("#P2YL");
    }

    @Test
    void synchronize_removesANewlyExcludedPlayerFromOtherResponses() {
        long clan = store("clan", CLAN, "{'tag':'#2PQ0LY','memberList':[{'tag':'#P2Y'},{'tag':'#P2YL'}]}");
        long war = store(
                "current_war",
                CLAN,
                "{'clan':{'members':[{'tag':'#P2YL','attacks':[{'attackerTag':'#P2YL','defenderTag':'#P2Y'}]}]}}");
        long unrelated = store("clan", new Tag("#9CUV"), "{'memberList':[{'tag':'#P2YL'}]}");

        exclusions("#P2Y").synchronize();

        assertThat(payload(clan)).doesNotContain("#P2Y\"").contains("#P2YL");
        assertThat(payload(war)).doesNotContain("#P2Y\"").contains("\"#0\"");
        assertThat(payload(unrelated)).contains("#P2YL");
    }

    @Test
    void synchronize_recordsTheExclusionAndAsksTheModulesToDeleteTheData() {
        var exclusions = exclusions("#P2Y", "#QG8");

        exclusions.synchronize();

        assertThat(exclusions.tags()).containsExactlyInAnyOrder(EXCLUDED, new Tag("#QG8"));
        assertThat(repository.tags()).containsExactlyInAnyOrder(EXCLUDED, new Tag("#QG8"));
        assertThat(events.stream(PlayerExcluded.class))
                .containsExactlyInAnyOrder(new PlayerExcluded(EXCLUDED), new PlayerExcluded(new Tag("#QG8")));
    }

    @Test
    void synchronize_leavesAPlayerExcludedEarlierAsItIs() {
        exclusions("#P2Y").synchronize();
        long laterResponse = store("clan", CLAN, "{'memberList':[{'tag':'#P2Y'}]}");
        events.clear();

        exclusions("#P2Y").synchronize();

        assertThat(events.stream(PlayerExcluded.class)).isEmpty();
        assertThat(payload(laterResponse)).contains("#P2Y");
        assertThat(dsl.fetchCount(EXCLUDED_PLAYERS)).isOne();
    }

    @Test
    void synchronize_endsTheExclusionOfAPlayerNoLongerConfigured() {
        exclusions("#P2Y", "#QG8").synchronize();

        var exclusions = exclusions("#QG8");
        exclusions.synchronize();

        assertThat(exclusions.tags()).containsExactly(new Tag("#QG8"));
        assertThat(repository.tags()).containsExactly(new Tag("#QG8"));
    }

    @Test
    void confirm_asksTheModulesAgainForEveryExcludedPlayer() {
        var exclusions = exclusions("#P2Y", "#QG8");
        exclusions.synchronize();
        events.clear();

        exclusions.confirm();

        assertThat(events.stream(PlayerExcluded.class))
                .containsExactlyInAnyOrder(new PlayerExcluded(EXCLUDED), new PlayerExcluded(new Tag("#QG8")));
    }
}
