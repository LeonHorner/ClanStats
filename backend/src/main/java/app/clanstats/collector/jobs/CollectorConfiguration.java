package app.clanstats.collector.jobs;

import app.clanstats.collector.CollectionCalendar;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CollectorProperties.class)
class CollectorConfiguration {

    /**
     * Runs the scheduled maintenance and metrics; {@code clanstats.scheduling.enabled=false} turns it
     * off, for example in tests that call the scheduled methods themselves.
     */
    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnBooleanProperty(name = "clanstats.scheduling.enabled", matchIfMissing = true)
    static class SchedulingConfiguration {}

    @Bean
    SchedulingPolicy schedulingPolicy(CollectorProperties properties, ObjectProvider<CollectionCalendar> calendars) {
        // Without a calendar (for example before Clan Games are implemented), no period is intensive.
        CollectionCalendar calendar = (from, to) -> calendars
                .orderedStream()
                .flatMap(c -> c.intensiveWindows(from, to).stream())
                .toList();
        return new SchedulingPolicy(properties, calendar);
    }

    @Bean
    RetryPolicy retryPolicy(CollectorProperties properties) {
        return new RetryPolicy(properties);
    }

    @Bean
    CollectorMetrics collectorMetrics(MeterRegistry registry) {
        return new CollectorMetrics(registry);
    }
}
