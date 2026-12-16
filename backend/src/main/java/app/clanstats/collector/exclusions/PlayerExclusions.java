package app.clanstats.collector.exclusions;

import app.clanstats.coc.Tag;
import app.clanstats.collector.PlayerExcluded;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Players excluded from collection on their request ({@code CLANSTATS_EXCLUDED_PLAYERS}). At
 * startup, before the collector starts, a newly excluded player's own responses and job are
 * deleted, they are removed from all other stored responses and {@link PlayerExcluded} asks the
 * other modules to delete their data. The collector leaves excluded players out of every new
 * response ({@link #tags()}).
 */
@Component
@EnableConfigurationProperties(ExclusionProperties.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PlayerExclusions implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PlayerExclusions.class);

    private final ExclusionRepository repository;
    private final ExclusionProperties properties;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final JsonMapper json;
    private final Clock clock;
    private volatile Set<Tag> tags = Set.of();

    PlayerExclusions(
            ExclusionRepository repository,
            ExclusionProperties properties,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            JsonMapper json,
            Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.events = events;
        this.transactions = transactions;
        this.json = json;
        this.clock = clock;
    }

    /** The excluded players. */
    public Set<Tag> tags() {
        return tags;
    }

    @Override
    public void run(ApplicationArguments args) {
        synchronize();
    }

    /** Makes the stored exclusions match the configuration; deletes the data of newly excluded players. */
    void synchronize() {
        Set<Tag> configured = properties.tags();
        Set<Tag> stored = repository.tags();
        Set<Tag> added = new HashSet<>(configured);
        added.removeAll(stored);
        Set<Tag> removed = new HashSet<>(stored);
        removed.removeAll(configured);
        Instant now = clock.instant();
        for (Tag tag : added) {
            transactions.executeWithoutResult(status -> exclude(tag, now));
        }
        transactions.executeWithoutResult(status -> repository.remove(removed));
        tags = configured;
        log.info(
                "Excluded players: {} configured, {} added, {} no longer excluded",
                configured.size(),
                added.size(),
                removed.size());
    }

    private void exclude(Tag tag, Instant now) {
        repository.deletePlayerResponsesAndJob(tag);
        int cleaned = 0;
        for (var key : repository.responsesMentioning(tag)) {
            var payload = repository.payload(key);
            if (payload.isPresent()) {
                JsonNode response = json.readTree(payload.get());
                if (ExcludedPlayerFilter.remove(response, Set.of(tag))) {
                    repository.replacePayload(key, json.writeValueAsString(response));
                    cleaned++;
                }
            }
        }
        repository.add(tag, now);
        events.publishEvent(new PlayerExcluded(tag));
        log.info("Excluded a player and removed them from {} stored responses", cleaned);
    }

    /** Daily: asks the modules again to delete the data of every excluded player. */
    @Scheduled(cron = "${clanstats.collector.maintenance-cron}", zone = "UTC")
    void confirm() {
        transactions.executeWithoutResult(status -> tags.forEach(tag -> events.publishEvent(new PlayerExcluded(tag))));
    }
}
