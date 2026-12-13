package app.clanstats.clans.internal;

import app.clanstats.coc.Tag;
import app.clanstats.collector.CollectionTargets;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Synchronizes {@code CLANSTATS_TRACKED_CLANS} into {@code tracked_clans} at startup and provides
 * the active tracked clans to the collector. Runs before the collector starts, which happens when
 * the application is ready.
 */
@Component
@EnableConfigurationProperties(ClansProperties.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class TrackedClanSynchronizer implements ApplicationRunner, CollectionTargets {

    private static final Logger log = LoggerFactory.getLogger(TrackedClanSynchronizer.class);

    private final TrackedClanRepository repository;
    private final ClansProperties properties;
    private final Clock clock;

    TrackedClanSynchronizer(TrackedClanRepository repository, ClansProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        synchronize();
    }

    @Transactional
    void synchronize() {
        List<Tag> configured = TrackedClanSync.configuredTags(properties.trackedClans());
        var plan = TrackedClanSync.plan(configured, repository.findAll());
        repository.add(plan.toAdd(), clock.instant());
        repository.setStatus(plan.toActivate(), TrackedClanSync.Status.ACTIVE);
        repository.setStatus(plan.toDeactivate(), TrackedClanSync.Status.INACTIVE);
        log.info(
                "Tracked clans: {} configured, {} added, {} reactivated, {} deactivated",
                configured.size(),
                plan.toAdd().size(),
                plan.toActivate().size(),
                plan.toDeactivate().size());
    }

    @Override
    public List<Tag> activeClans() {
        return repository.activeTags();
    }
}
