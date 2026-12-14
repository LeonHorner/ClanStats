package app.clanstats.wars.internal;

import app.clanstats.clans.ClanDirectory;
import app.clanstats.coc.WarState;
import app.clanstats.collector.CurrentWarSnapshotStored;
import app.clanstats.collector.SnapshotHistory;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stores wars, participants and attacks from current war snapshots. Processing is idempotent, a
 * snapshot older than the stored war is ignored, and wars can be recomputed from raw snapshots.
 */
@Component
class WarProcessor {

    /** Snapshots of a war are fetched until shortly after it ends; wars last at most a few days. */
    private static final Duration WAR_SNAPSHOT_SPAN = Duration.ofDays(4);

    private static final Logger log = LoggerFactory.getLogger(WarProcessor.class);

    private final WarRepository repository;
    private final ClanDirectory directory;
    private final SnapshotHistory history;
    private final JsonMapper json;

    WarProcessor(WarRepository repository, ClanDirectory directory, SnapshotHistory history, JsonMapper json) {
        this.repository = repository;
        this.directory = directory;
        this.history = history;
        this.json = json;
    }

    @Transactional
    public void process(CurrentWarSnapshotStored snapshot) {
        Optional<WarSnapshot> parsed = parse(snapshot);
        if (parsed.isEmpty()) {
            return;
        }
        WarSnapshot war = parsed.get();
        long clanId =
                directory.clanId(war.clan().tag(), war.clan().name(), war.clan().badgeUrl(), snapshot.fetchedAt());
        if (repository
                .updatedAt(clanId, war.preparationStartTime())
                .filter(stored -> stored.isAfter(snapshot.fetchedAt()))
                .isPresent()) {
            log.debug("Ignoring war snapshot {} older than the stored war", snapshot.snapshotId());
            return;
        }
        WarResult result = war.state() == WarState.ENDED
                ? WarResult.of(
                        war.clan().stars(),
                        war.opponent().stars(),
                        war.clan().destruction(),
                        war.opponent().destruction())
                : null;
        int missed = repository.endMissedWars(clanId, war.preparationStartTime());
        if (missed > 0) {
            log.warn(
                    "The end of {} earlier war(s) of {} was not observed; their result is unknown",
                    missed,
                    war.clan().tag());
        }
        long warId = repository.upsertWar(clanId, war, result, snapshot.fetchedAt());
        repository.upsertParticipants(warId, Side.CLAN, war.clan());
        repository.upsertParticipants(warId, Side.OPPONENT, war.opponent());
        repository.upsertAttacks(warId, war.attacks());
    }

    /** Deletes the wars prepared in {@code [from, to)} and derives them again from raw snapshots. */
    @Transactional
    public void recompute(Instant from, Instant to) {
        int deleted = repository.deleteWars(from, to);
        history.forEachCurrentWarSnapshot(from, to.plus(WAR_SNAPSHOT_SPAN), this::process);
        log.info("Recomputed wars prepared between {} and {} (replaced {})", from, to, deleted);
    }

    private Optional<WarSnapshot> parse(CurrentWarSnapshotStored snapshot) {
        try {
            return WarSnapshot.parse(json.readTree(snapshot.payload()), snapshot.clanTag());
        } catch (JacksonException e) {
            log.warn("Ignoring unreadable war snapshot {}", snapshot.snapshotId());
            return Optional.empty();
        }
    }
}
