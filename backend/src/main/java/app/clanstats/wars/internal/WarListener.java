package app.clanstats.wars.internal;

import app.clanstats.collector.CurrentWarSnapshotStored;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class WarListener {

    private final WarProcessor processor;

    WarListener(WarProcessor processor) {
        this.processor = processor;
    }

    @ApplicationModuleListener
    void on(CurrentWarSnapshotStored snapshot) {
        processor.process(snapshot);
    }
}
