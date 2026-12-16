package app.clanstats.raids.internal;

import app.clanstats.collector.PlayerExcluded;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Removes an excluded player from the Raid Weekends. */
@Component
class RaidExclusionListener {

    private final RaidRepository repository;

    RaidExclusionListener(RaidRepository repository) {
        this.repository = repository;
    }

    @ApplicationModuleListener
    void on(PlayerExcluded exclusion) {
        repository.deleteMember(exclusion.playerTag());
    }
}
