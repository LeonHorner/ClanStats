package app.clanstats.clans.internal;

import app.clanstats.collector.PlayerExcluded;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Deletes an excluded player with everything that refers to them by player id. */
@Component
class ClanExclusionListener {

    private final ClanRepository repository;

    ClanExclusionListener(ClanRepository repository) {
        this.repository = repository;
    }

    @ApplicationModuleListener
    void on(PlayerExcluded exclusion) {
        repository.deletePlayer(exclusion.playerTag());
    }
}
