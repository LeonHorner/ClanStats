package app.clanstats.donations.internal;

import app.clanstats.collector.ClanSnapshotStored;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class DonationListener {

    private final DonationProcessor processor;

    DonationListener(DonationProcessor processor) {
        this.processor = processor;
    }

    @ApplicationModuleListener
    void on(ClanSnapshotStored snapshot) {
        processor.process(snapshot);
    }
}
