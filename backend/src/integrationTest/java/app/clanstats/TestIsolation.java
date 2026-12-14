package app.clanstats;

import java.util.List;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;
import org.springframework.test.context.transaction.TransactionalTestExecutionListener;

/**
 * Keeps integration tests independent of each other, whatever order they run in: before each test of
 * a Spring context, the {@link MutableClock} is set back to {@link IntegrationTestConfiguration#NOW}
 * and every table except the migration history is emptied, including data stored at startup. A test
 * sets up all data it needs itself. Registered for all Spring tests in {@code META-INF/spring.factories};
 * runs before a test transaction starts.
 */
public class TestIsolation implements TestExecutionListener, Ordered {

    @Override
    public int getOrder() {
        return new TransactionalTestExecutionListener().getOrder() - 1;
    }

    @Override
    public void beforeTestMethod(TestContext testContext) {
        ApplicationContext context = testContext.getApplicationContext();
        context.getBeanProvider(MutableClock.class).ifAvailable(clock -> clock.set(IntegrationTestConfiguration.NOW));
        context.getBeanProvider(DataSource.class).ifAvailable(TestIsolation::emptyTables);
    }

    private static void emptyTables(DataSource dataSource) {
        var jdbc = JdbcClient.create(dataSource);
        // Partitions of api_snapshots are emptied with their parent table.
        List<@Nullable String> tables = jdbc.sql("""
                        select quote_ident(c.relname) from pg_class c
                        join pg_namespace n on n.oid = c.relnamespace
                        where n.nspname = 'public' and c.relkind in ('r', 'p') and not c.relispartition
                        and c.relname <> 'flyway_schema_history'
                        """).query(String.class).list();
        if (!tables.isEmpty()) {
            jdbc.sql("truncate " + tables.stream().collect(Collectors.joining(", ")) + " restart identity")
                    .update();
        }
    }
}
