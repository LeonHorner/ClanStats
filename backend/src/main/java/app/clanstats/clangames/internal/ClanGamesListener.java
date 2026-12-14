package app.clanstats.clangames.internal;

import app.clanstats.collector.PlayerSnapshotStored;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class ClanGamesListener {

    private final ClanGamesProcessor processor;

    ClanGamesListener(ClanGamesProcessor processor) {
        this.processor = processor;
    }

    @ApplicationModuleListener
    void on(PlayerSnapshotStored snapshot) {
        processor.process(snapshot);
    }
}
