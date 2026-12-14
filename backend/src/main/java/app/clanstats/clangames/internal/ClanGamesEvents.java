package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.EventSync.ConfiguredEvent;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores the configured Clan Games events and targets at startup, and refuses to start if a target
 * exceeds the points cap of an event it applies to.
 */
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
        syncTargets();
        validateTargets();
    }

    private void syncTargets() {
        var configured = properties.targets().stream()
                .map(ClanGamesProperties.TargetProperties::toTarget)
                .toList();
        var plan = TargetSync.plan(configured, repository.targets(), clock.instant());
        plan.toAdd().forEach(repository::insertTarget);
        plan.toUpdate().forEach(repository::updateTarget);
        plan.conflicts()
                .forEach(target -> log.warn(
                        "Ignoring the configuration of the Clan Games target valid from {}: it is in force and keeps its stored points",
                        target.validFrom()));
        log.info(
                "Clan Games targets: {} configured, {} added, {} updated",
                configured.size(),
                plan.toAdd().size(),
                plan.toUpdate().size());
    }

    private void validateTargets() {
        var targets = new ClanGamesTargets(repository.targets().stream()
                .map(TargetSync.StoredTarget::target)
                .toList());
        List<String> violations = targets.violations(repository.events());
        if (!violations.isEmpty()) {
            throw new IllegalStateException(String.join("; ", violations));
        }
    }
}
