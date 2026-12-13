package app.clanstats.collector.jobs;

import app.clanstats.collector.CollectionCalendar;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CollectorProperties.class)
@EnableScheduling
class CollectorConfiguration {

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
