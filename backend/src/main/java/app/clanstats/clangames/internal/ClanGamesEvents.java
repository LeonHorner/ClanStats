package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.EventSync.ConfiguredEvent;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Stores the configured Clan Games events at startup. */
@Component
@EnableConfigurationProperties(ClanGamesProperties.class)
class ClanGamesEvents implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ClanGamesEvents.class);

    private final ClanGamesRepository repository;
    private final ClanGamesProperties properties;
    private final Clock clock;

    ClanGamesEvents(ClanGamesRepository repository, ClanGamesProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        var configured = properties.events().stream()
                .map(event -> new ConfiguredEvent(event.start(), event.end(), event.pointsCap()))
                .toList();
        var plan = EventSync.plan(configured, repository.events(), clock.instant());
        plan.toAdd().forEach(repository::insertEvent);
        plan.toUpdate().forEach(repository::updateEvent);
        plan.conflicts()
                .forEach(event -> log.warn(
                        "Ignoring the configuration of Clan Games event {}: it has started and keeps its stored rules",
                        event.start()));
        log.info(
                "Clan Games events: {} configured, {} added, {} updated",
                configured.size(),
                plan.toAdd().size(),
                plan.toUpdate().size());
    }
}
