package app.clanstats.collector;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Consumer;

/** Reads stored raw snapshots again, for example to recompute statistics after a processing bug. */
public interface SnapshotHistory {

    /**
     * The fetch time of the oldest stored snapshot of any kind, or empty if none is stored. Statistics
     * derived from older responses cannot be derived again: their snapshots are past the retention or
     * were never stored.
     */
    Optional<Instant> oldestFetchedAt();

    /**
     * Fails unless stored snapshots reach back to {@code since}, so that a recompute that deletes what
     * was derived from then on can derive all of it again.
     *
     * @throws IncompleteSnapshotsException if older snapshots would be needed
     */
    default void requireSnapshotsSince(Instant since) {
        Optional<Instant> oldest = oldestFetchedAt();
        if (oldest.isEmpty() || oldest.get().isAfter(since)) {
            throw new IncompleteSnapshotsException(since, oldest);
        }
    }

    /** Passes every successful clan snapshot of the clan fetched in {@code [from, to)} in fetch order. */
    void forEachClanSnapshot(Tag clanTag, Instant from, Instant to, Consumer<ClanSnapshotStored> action);

    /** Passes every successful player snapshot fetched in {@code [from, to)} in fetch order. */
    void forEachPlayerSnapshot(Instant from, Instant to, Consumer<PlayerSnapshotStored> action);

    /** Passes every successful current war snapshot fetched in {@code [from, to)} in fetch order. */
    void forEachCurrentWarSnapshot(Instant from, Instant to, Consumer<CurrentWarSnapshotStored> action);

    /** Passes every successful Clan War League group snapshot fetched in {@code [from, to)} in fetch order. */
    void forEachLeagueGroupSnapshot(Instant from, Instant to, Consumer<LeagueGroupSnapshotStored> action);

    /** Passes every successful Raid Weekends snapshot of the clan fetched in {@code [from, to)} in fetch order. */
    void forEachCapitalRaidsSnapshot(
            Tag clanTag, Instant from, Instant to, Consumer<CapitalRaidsSnapshotStored> action);

    /** Passes every successful Clan War League war snapshot fetched in {@code [from, to)} in fetch order. */
    void forEachLeagueWarSnapshot(Instant from, Instant to, Consumer<LeagueWarSnapshotStored> action);
}
