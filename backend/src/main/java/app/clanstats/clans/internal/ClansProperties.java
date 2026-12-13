package app.clanstats.clans.internal;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the clans module ({@code clanstats}).
 *
 * @param trackedClans tags of the clans to collect, from {@code CLANSTATS_TRACKED_CLANS}
 */
@ConfigurationProperties("clanstats")
record ClansProperties(List<String> trackedClans) {}
