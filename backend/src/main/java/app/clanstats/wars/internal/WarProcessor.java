package app.clanstats.wars.internal;

import app.clanstats.clans.ClanDirectory;
import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import app.clanstats.collector.CurrentWarSnapshotStored;
import app.clanstats.collector.IncompleteSnapshotsException;
import app.clanstats.collector.LeagueGroupSnapshotStored;
import app.clanstats.collector.LeagueWarSnapshotStored;
import app.clanstats.collector.SnapshotHistory;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stores wars, participants and attacks from current war and Clan War League snapshots. Processing is idempotent, a
 * snapshot older than the stored war is ignored, and wars can be recomputed from raw snapshots.
 */
@Component
class WarProcessor {

    /** Snapshots of a war are fetched until shortly after it ends; wars last at most a few days. */
    private static final Duration WAR_SNAPSHOT_SPAN = Duration.ofDays(4);

    /** A league group lists the war tags of rounds up to about ten days before their wars. */
    private static final Duration LEAGUE_SPAN = Duration.ofDays(10);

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
        Optional<JsonNode> body = read(snapshot.snapshotId(), snapshot.payload());
        body.flatMap(war -> WarSnapshot.parse(war, snapshot.clanTag()))
                .ifPresent(war -> store(war, snapshot.clanTag(), snapshot.snapshotId(), snapshot.fetchedAt(), null));
    }

    /** Stores a tracked clan's league group with the war tags of its rounds. */
    @Transactional
    public void process(LeagueGroupSnapshotStored snapshot) {
        Optional<LeagueGroup> parsed = read(snapshot.snapshotId(), snapshot.payload())
                .flatMap(group -> LeagueGroup.parse(group, snapshot.clanTag()));
        if (parsed.isEmpty()) {
            return;
        }
        LeagueGroup group = parsed.get();
        long clanId = directory.clanId(
                group.clan().tag(), group.clan().name(), group.clan().badgeUrl(), snapshot.fetchedAt());
        if (repository
                .groupUpdatedAt(clanId, group.season())
                .filter(stored -> stored.isAfter(snapshot.fetchedAt()))
                .isPresent()) {
            log.debug("Ignoring league group snapshot {} older than the stored group", snapshot.snapshotId());
            return;
        }
        repository.upsertGroup(clanId, group, snapshot.fetchedAt());
    }

    /**
     * Stores a league war if a tracked clan whose stored group lists its war tag takes part in it. A
     * war fetched before its group was stored is skipped; its next fetch stores it.
     */
    @Transactional
    public void process(LeagueWarSnapshotStored snapshot) {
        Optional<JsonNode> body = read(snapshot.snapshotId(), snapshot.payload());
        if (body.isEmpty()) {
            return;
        }
        for (var round : repository.groupRounds(snapshot.warTag())) {
            WarSnapshot.parseLeague(body.get(), round.clanTag())
                    .ifPresent(war -> store(
                            war,
                            round.clanTag(),
                            snapshot.snapshotId(),
                            snapshot.fetchedAt(),
                            new WarRepository.LeagueRound(round.season(), round.round(), snapshot.warTag())));
        }
    }

    /** Stores a war that was observed for the tracked clan {@code observer}. */
    private void store(
            WarSnapshot war,
            Tag observer,
            long snapshotId,
            Instant fetchedAt,
            WarRepository.@Nullable LeagueRound league) {
        WarSnapshot.Team clan = war.team(observer);
        directory.clanId(clan.tag(), clan.name(), clan.badgeUrl(), fetchedAt);
        if (repository
                .lockAndGetUpdatedAt(war)
                .filter(stored -> stored.isAfter(fetchedAt))
                .isPresent()) {
            log.debug("Ignoring war snapshot {} older than the stored war", snapshotId);
            return;
        }
        WarWinner winner = war.state() == WarState.ENDED
                ? WarWinner.of(
                        war.clan1().stars(),
                        war.clan2().stars(),
                        war.clan1().destruction(),
                        war.clan2().destruction())
                : null;
        if (league == null) {
            int missed = repository.endMissedWars(observer, war.preparationStartTime());
            if (missed > 0) {
                log.warn(
                        "The end of {} earlier war(s) of {} was not observed; their result is unknown",
                        missed,
                        observer);
            }
        }
        long warId = repository.upsertWar(war, winner, fetchedAt, league);
        repository.upsertParticipants(warId, war.clan1());
        repository.upsertParticipants(warId, war.clan2());
        repository.upsertAttacks(warId, war.attacks());
    }

    /**
     * Deletes the wars prepared in {@code [from, to)} and derives them again from raw snapshots:
     * league groups first, so that league wars find their round.
     *
     * @throws IncompleteSnapshotsException if a war was derived from a snapshot that is no longer
     *     stored, or never was; nothing is deleted then
     */
    @Transactional
    public void recompute(Instant from, Instant to) {
        repository.earliestUpdate(from, to).ifPresent(history::requireSnapshotsSince);
        int deleted = repository.deleteWars(from, to);
        Instant until = to.plus(WAR_SNAPSHOT_SPAN);
        history.forEachLeagueGroupSnapshot(from.minus(LEAGUE_SPAN), until, this::process);
        history.forEachCurrentWarSnapshot(from, until, this::process);
        history.forEachLeagueWarSnapshot(from, until, this::process);
        log.info("Recomputed wars prepared between {} and {} (replaced {})", from, to, deleted);
    }

    private Optional<JsonNode> read(long snapshotId, String payload) {
        try {
            return Optional.of(json.readTree(payload));
        } catch (JacksonException e) {
            log.warn("Ignoring unreadable snapshot {}", snapshotId);
            return Optional.empty();
        }
    }
}
