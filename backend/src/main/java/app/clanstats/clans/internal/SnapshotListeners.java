package app.clanstats.clans.internal;

import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.PlayerSnapshotStored;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Processes collector snapshots asynchronously after the collector's transaction committed. */
@Component
class SnapshotListeners {

    private final SnapshotProcessor processor;

    SnapshotListeners(SnapshotProcessor processor) {
        this.processor = processor;
    }

    @ApplicationModuleListener
    void on(ClanSnapshotStored snapshot) {
        processor.process(snapshot);
    }

    @ApplicationModuleListener
    void on(PlayerSnapshotStored snapshot) {
        processor.process(snapshot);
    }
}
