package app.clanstats.raids.internal;

import app.clanstats.collector.CapitalRaidsSnapshotStored;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class RaidListener {

    private final RaidProcessor processor;

    RaidListener(RaidProcessor processor) {
        this.processor = processor;
    }

    @ApplicationModuleListener
    void on(CapitalRaidsSnapshotStored snapshot) {
        processor.process(snapshot);
    }
}
