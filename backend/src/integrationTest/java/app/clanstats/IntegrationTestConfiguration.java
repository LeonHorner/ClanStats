package app.clanstats;

import java.time.Instant;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Shared setup of integration tests: a PostgreSQL container, a clock that only moves when a test
 * moves it, and listeners of events between modules that run in the publishing thread right after
 * its transaction commits, so a test sees their results without waiting. {@link TestIsolation}
 * resets the clock and empties the database before each test.
 */
@TestConfiguration(proxyBeanMethods = false)
public class IntegrationTestConfiguration {

    /** The time of the clock at the start of each test. */
    public static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer("postgres:19-alpine");
    }

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock(NOW);
    }

    /** Replaces the asynchronous executor of {@code @ApplicationModuleListener} methods. */
    @Bean
    TaskExecutor taskExecutor() {
        return new SyncTaskExecutor();
    }
}
