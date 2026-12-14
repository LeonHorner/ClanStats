package app.clanstats;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Events between modules are stored in the event publication registry until their listeners complete,
 * so an event whose listener failed or did not run before a shutdown is delivered after the restart.
 * Listeners run in the publishing thread, as in all integration tests, so the test needs no waiting.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EventPublicationRestartIT {

    private final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine");

    @BeforeAll
    void startDatabase() {
        postgres.start();
    }

    @AfterAll
    void stopDatabase() {
        postgres.stop();
    }

    @Test
    void eventWithFailedListener_isDeliveredAgainAfterRestart() {
        try (var beforeRestart = start(true)) {
            publish(beforeRestart, new RestartTestEvent("event-1"));

            assertThat(beforeRestart.getBean(RestartTestListener.class).attempts())
                    .isOne();
            assertThat(incompletePublications(beforeRestart)).isEqualTo(1);
        }

        try (var afterRestart = start(false)) {
            assertThat(incompletePublications(afterRestart)).isZero();
            assertThat(afterRestart.getBean(RestartTestListener.class).received())
                    .containsExactly(new RestartTestEvent("event-1"));
        }
    }

    private ConfigurableApplicationContext start(boolean listenerFails) {
        // Command line arguments take precedence over application.yaml, unlike default properties.
        return new SpringApplicationBuilder(ClanStatsApplication.class, RestartTestConfiguration.class)
                .run(
                        "--spring.datasource.url=" + postgres.getJdbcUrl(),
                        "--spring.datasource.username=" + postgres.getUsername(),
                        "--spring.datasource.password=" + postgres.getPassword(),
                        "--server.port=0",
                        "--restart-test.listener-fails=" + listenerFails);
    }

    private static void publish(ConfigurableApplicationContext context, RestartTestEvent event) {
        context.getBean(TransactionTemplate.class).executeWithoutResult(status -> context.publishEvent(event));
    }

    private static long incompletePublications(ConfigurableApplicationContext context) {
        return context.getBean(JdbcClient.class)
                .sql("select count(*) from event_publication where completion_date is null")
                .query(Long.class)
                .single();
    }

    record RestartTestEvent(String name) {}

    static class RestartTestListener {

        private final boolean fails;
        private final AtomicInteger attempts = new AtomicInteger();
        private final List<RestartTestEvent> received = new CopyOnWriteArrayList<>();

        RestartTestListener(boolean fails) {
            this.fails = fails;
        }

        @ApplicationModuleListener
        void on(RestartTestEvent event) {
            attempts.incrementAndGet();
            if (fails) {
                throw new IllegalStateException("Simulated listener failure");
            }
            received.add(event);
        }

        int attempts() {
            return attempts.get();
        }

        List<RestartTestEvent> received() {
            return received;
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RestartTestConfiguration {

        /** Runs listeners in the publishing thread, as {@link IntegrationTestConfiguration} does. */
        @Bean
        TaskExecutor taskExecutor() {
            return new SyncTaskExecutor();
        }

        @Bean
        RestartTestListener restartTestListener(@Value("${restart-test.listener-fails}") boolean fails) {
            return new RestartTestListener(fails);
        }
    }
}
