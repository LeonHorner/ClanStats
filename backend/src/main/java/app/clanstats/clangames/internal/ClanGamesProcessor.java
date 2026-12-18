package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.ClanGamesRules.Assignment;
import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.clangames.internal.ClanGamesRules.Observation;
import app.clanstats.clans.ClanDirectory;
import app.clanstats.collector.IncompleteSnapshotsException;
import app.clanstats.collector.PlayerSnapshotStored;
import app.clanstats.collector.SnapshotHistory;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Derives Clan Games results from player snapshots. Snapshots without a valid {@code Games
 * Champion} value are skipped, so missing data never counts as zero.
 */
@Component
class ClanGamesProcessor {

    private static final Logger log = LoggerFactory.getLogger(ClanGamesProcessor.class);

    private final ClanGamesRepository repository;
    private final ClanDirectory directory;
    private final SnapshotHistory history;
    private final ClanGamesRules rules;
    private final ClanGamesProperties properties;
    private final JsonMapper json;

    ClanGamesProcessor(
            ClanGamesRepository repository,
            ClanDirectory directory,
            SnapshotHistory history,
            ClanGamesProperties properties,
            JsonMapper json) {
        this.repository = repository;
        this.directory = directory;
        this.history = history;
        this.rules = new ClanGamesRules(properties.baselineWindow(), properties.settleWindow());
        this.properties = properties;
        this.json = json;
    }

    @Transactional
    public void process(PlayerSnapshotStored snapshot) {
        process(snapshot, repository.events());
    }

    /**
     * Deletes the results of an event and derives them again from the stored raw snapshots.
     *
     * @throws IncompleteSnapshotsException if a result was derived from a snapshot that is no longer
     *     stored, or never was; nothing is deleted then
     */
    @Transactional
    public void recompute(long eventId) {
        Event event = repository.event(eventId).orElseThrow(() -> new IllegalArgumentException("No event " + eventId));
        repository.earliestBaseline(eventId).ifPresent(history::requireSnapshotsSince);
        int deleted = repository.deleteResults(eventId);
        history.forEachPlayerSnapshot(
                event.start().minus(properties.baselineWindow()),
                event.end().plus(properties.settleWindow()),
                snapshot -> process(snapshot, List.of(event)));
        log.info("Recomputed Clan Games event {} (replaced {} results)", eventId, deleted);
    }

    private void process(PlayerSnapshotStored snapshot, List<Event> events) {
        List<Assignment> assignments = rules.assign(events, snapshot.fetchedAt());
        if (assignments.isEmpty()) {
            return;
        }
        Optional<PlayerSnapshot> parsed = parse(snapshot);
        if (parsed.isEmpty()) {
            log.warn("Ignoring unreadable player snapshot {}", snapshot.snapshotId());
            return;
        }
        PlayerSnapshot player = parsed.get();
        OptionalLong value = player.gamesChampion();
        if (value.isEmpty()) {
            log.debug("Player snapshot {} has no valid Games Champion value", snapshot.snapshotId());
            return;
        }
        long playerId = directory.playerId(player.tag(), player.name(), player.townHallLevel(), snapshot.fetchedAt());
        Optional<Long> clanId = Optional.ofNullable(player.clan())
                .map(clan -> directory.clanId(clan.tag(), clan.name(), clan.badgeUrl(), snapshot.fetchedAt()));
        var observation = new Observation(value.getAsLong(), snapshot.fetchedAt());
        for (Assignment assignment : assignments) {
            apply(assignment, playerId, clanId, observation, player.townHallLevel());
        }
    }

    private void apply(
            Assignment assignment,
            long playerId,
            Optional<Long> observedClan,
            Observation observation,
            int townHallLevel) {
        Event event = assignment.event();
        var stored = repository.result(event.id(), playerId);
        var merged = rules.merge(
                event,
                stored.map(ClanGamesRepository.StoredResult::result).orElse(null),
                observation,
                assignment.phase());
        if (merged.isEmpty()) {
            log.warn("Ignoring inconsistent Games Champion value {} at {}", observation.value(), observation.at());
            return;
        }
        // The result belongs to the clan of the latest observation.
        boolean latest = merged.get().latest().equals(observation);
        Optional<Long> clan = latest
                ? observedClan.or(() -> stored.map(ClanGamesRepository.StoredResult::clanId))
                : stored.map(ClanGamesRepository.StoredResult::clanId).or(() -> observedClan);
        if (clan.isEmpty()) {
            log.debug("Skipping Clan Games observation of a player without clan");
            return;
        }
        if (assignment.phase() == ClanGamesRules.Phase.COUNTING) {
            repository.addObservation(event.id(), playerId, observation);
        }
        // The Town Hall level at the baseline decides the player's target.
        @Nullable
        Integer baselineTownHall = merged.get().baseline().equals(observation)
                ? Integer.valueOf(townHallLevel)
                : stored.map(ClanGamesRepository.StoredResult::baselineTownHallLevel)
                        .orElse(null);
        var result = new ClanGamesRepository.StoredResult(merged.get(), clan.get(), baselineTownHall);
        if (stored.isPresent() && stored.get().equals(result)) {
            return;
        }
        repository.save(event.id(), playerId, result);
    }

    private Optional<PlayerSnapshot> parse(PlayerSnapshotStored snapshot) {
        try {
            return PlayerSnapshot.parse(json.readTree(snapshot.payload()));
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }
}
