package app.clanstats.collector;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.function.Consumer;

/** Reads stored raw snapshots again, for example to recompute statistics after a processing bug. */
public interface SnapshotHistory {

    /** Passes every successful clan snapshot of the clan fetched in {@code [from, to)} in fetch order. */
    void forEachClanSnapshot(Tag clanTag, Instant from, Instant to, Consumer<ClanSnapshotStored> action);

    /** Passes every successful player snapshot fetched in {@code [from, to)} in fetch order. */
    void forEachPlayerSnapshot(Instant from, Instant to, Consumer<PlayerSnapshotStored> action);

    /** Passes every successful current war snapshot fetched in {@code [from, to)} in fetch order. */
    void forEachCurrentWarSnapshot(Instant from, Instant to, Consumer<CurrentWarSnapshotStored> action);
}
