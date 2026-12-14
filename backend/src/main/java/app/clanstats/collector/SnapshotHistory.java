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

    /** Passes every successful Clan War League group snapshot fetched in {@code [from, to)} in fetch order. */
    void forEachLeagueGroupSnapshot(Instant from, Instant to, Consumer<LeagueGroupSnapshotStored> action);

    /** Passes every successful Raid Weekends snapshot of the clan fetched in {@code [from, to)} in fetch order. */
    void forEachCapitalRaidsSnapshot(
            Tag clanTag, Instant from, Instant to, Consumer<CapitalRaidsSnapshotStored> action);

    /** Passes every successful Clan War League war snapshot fetched in {@code [from, to)} in fetch order. */
    void forEachLeagueWarSnapshot(Instant from, Instant to, Consumer<LeagueWarSnapshotStored> action);
}
