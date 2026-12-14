package app.clanstats.collector.jobs;

import java.time.Duration;

/** Collector settings with the defaults of {@code application.yaml}. */
public final class TestProperties {

    private TestProperties() {}

    public static CollectorProperties defaults() {
        return new CollectorProperties(
                4,
                Duration.ofSeconds(1),
                Duration.ofMinutes(10),
                Duration.ofMinutes(30),
                Duration.ofHours(6),
                Duration.ofMinutes(15),
                Duration.ofMinutes(5),
                Duration.ofMinutes(15),
                Duration.ofMinutes(30),
                Duration.ofMinutes(1),
                Duration.ofMinutes(1),
                Duration.ofHours(1),
                Duration.ofMinutes(5),
                Duration.ofHours(6),
                Duration.ofDays(1),
                Duration.ofHours(1),
                Duration.ofHours(6));
    }
}
