package app.clanstats.raids.internal;

import app.clanstats.clans.ClanDirectory;
import app.clanstats.coc.Tag;
import app.clanstats.collector.CapitalRaidsSnapshotStored;
import app.clanstats.collector.IncompleteSnapshotsException;
import app.clanstats.collector.SnapshotHistory;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stores the Raid Weekends of tracked clans from their snapshots. Processing is idempotent, a
 * snapshot older than a stored weekend does not change it, and weekends can be recomputed from raw
 * snapshots.
 */
@Component
class RaidProcessor {

    private static final Logger log = LoggerFactory.getLogger(RaidProcessor.class);

    private final RaidRepository repository;
    private final ClanDirectory directory;
    private final SnapshotHistory history;
    private final JsonMapper json;
    private final Clock clock;

    RaidProcessor(
            RaidRepository repository, ClanDirectory directory, SnapshotHistory history, JsonMapper json, Clock clock) {
        this.repository = repository;
        this.directory = directory;
        this.history = history;
        this.json = json;
        this.clock = clock;
    }

    /**
     * Stores the weekends of the snapshot. A clan that is not stored yet is skipped: its first clan
     * snapshot stores it, and the next Raid Weekends fetch stores the weekends.
     */
    @Transactional
    public void process(CapitalRaidsSnapshotStored snapshot) {
        List<RaidWeekend> weekends = parse(snapshot);
        Optional<Long> clanId = directory.knownClanId(snapshot.clanTag());
        if (weekends.isEmpty() || clanId.isEmpty()) {
            return;
        }
        for (RaidWeekend weekend : weekends) {
            if (repository
                    .updatedAt(clanId.get(), weekend.startTime())
                    .filter(stored -> stored.isAfter(snapshot.fetchedAt()))
                    .isPresent()) {
                log.debug("Ignoring Raid Weekends snapshot {} older than the stored weekend", snapshot.snapshotId());
                continue;
            }
            repository.upsert(clanId.get(), weekend, snapshot.fetchedAt());
        }
    }

    /**
     * Deletes the clan's weekends and derives them again from raw snapshots.
     *
     * @throws IncompleteSnapshotsException if a weekend was derived from a snapshot that is no longer
     *     stored, or never was; nothing is deleted then
     */
    @Transactional
    public void recompute(Tag clanTag) {
        Optional<Long> clanId = directory.knownClanId(clanTag);
        if (clanId.isEmpty()) {
            return;
        }
        repository.earliestUpdate(clanId.get()).ifPresent(history::requireSnapshotsSince);
        int deleted = repository.deleteWeekends(clanId.get());
        history.forEachCapitalRaidsSnapshot(clanTag, Instant.EPOCH, clock.instant(), this::process);
        log.info("Recomputed the Raid Weekends of {} (replaced {})", clanTag, deleted);
    }

    private List<RaidWeekend> parse(CapitalRaidsSnapshotStored snapshot) {
        try {
            return RaidWeekend.parseAll(json.readTree(snapshot.payload()));
        } catch (JacksonException e) {
            log.warn("Ignoring unreadable Raid Weekends snapshot {}", snapshot.snapshotId());
            return List.of();
        }
    }
}
