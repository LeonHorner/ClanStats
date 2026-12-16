package app.clanstats.wars.internal;

import app.clanstats.collector.PlayerExcluded;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Removes an excluded player from the wars. */
@Component
class WarExclusionListener {

    private final WarRepository repository;

    WarExclusionListener(WarRepository repository) {
        this.repository = repository;
    }

    @ApplicationModuleListener
    void on(PlayerExcluded exclusion) {
        repository.removePlayer(exclusion.playerTag());
    }
}
