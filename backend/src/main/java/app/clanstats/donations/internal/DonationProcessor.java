package app.clanstats.donations.internal;

import app.clanstats.clans.ClanDirectory;
import app.clanstats.coc.Tag;
import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.IncompleteSnapshotsException;
import app.clanstats.collector.SnapshotHistory;
import app.clanstats.donations.internal.DonationRules.Counters;
import app.clanstats.donations.internal.DonationRules.Gain;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Derives donation gains from clan snapshots. Snapshots are processed in fetch order per clan;
 * a snapshot that is not newer than the latest processed one is ignored, so events may be delivered
 * again. Members whose counters are missing keep their previous counters, so missing data never
 * counts as a reset.
 */
@Component
class DonationProcessor {

    private record Tracked(Tag tag, long playerId, Counters counters) {}

    private static final Logger log = LoggerFactory.getLogger(DonationProcessor.class);

    private final DonationRepository repository;
    private final ClanDirectory directory;
    private final SnapshotHistory history;
    private final JsonMapper json;
    private final Clock clock;

    DonationProcessor(
            DonationRepository repository,
            ClanDirectory directory,
            SnapshotHistory history,
            JsonMapper json,
            Clock clock) {
        this.repository = repository;
        this.directory = directory;
        this.history = history;
        this.json = json;
        this.clock = clock;
    }

    @Transactional
    public void process(ClanSnapshotStored snapshot) {
        Optional<ClanMembers> parsed = parse(snapshot);
        if (parsed.isEmpty()) {
            log.warn("Ignoring unreadable clan snapshot {}", snapshot.snapshotId());
            return;
        }
        ClanMembers clan = parsed.get();
        Instant at = snapshot.fetchedAt();
        long clanId = directory.clanId(clan.tag(), clan.name(), clan.badgeUrl(), at);
        Optional<Instant> latest = repository.latestSnapshot(clanId);
        if (latest.isPresent() && !at.isAfter(latest.get())) {
            log.debug("Ignoring clan snapshot {} not newer than the processed ones", snapshot.snapshotId());
            return;
        }
        Map<Tag, Counters> previous =
                latest.map(time -> repository.countersAt(clanId, time)).orElse(null);
        List<Tracked> members = new ArrayList<>();
        for (ClanMembers.Member member : clan.members()) {
            Counters counters = member.counters() != null
                    ? member.counters()
                    : previous == null ? null : previous.get(member.tag());
            if (counters != null) {
                long playerId = directory.playerId(member.tag(), member.name(), member.townHallLevel(), at);
                members.add(new Tracked(member.tag(), playerId, counters));
            }
        }
        Map<Tag, Counters> current = members.stream().collect(Collectors.toMap(Tracked::tag, Tracked::counters));
        var diff = DonationRules.diff(previous, current);
        if (diff.seasonReset()) {
            // Kept in the log to derive the game's reset schedule later; seasons are calendar months for now.
            log.info(
                    "Donation counters of most members of clan {} were reset between {} and {}",
                    clan.tag(),
                    latest.map(Instant::toString).orElse("?"),
                    at);
        }
        for (Tracked member : members) {
            Gain gain = diff.gains().get(member.tag());
            if (gain != null) {
                latest.ifPresent(from -> repository.addGain(clanId, member.playerId(), gain, from, at));
            }
            repository.saveCounters(clanId, member.playerId(), member.counters(), at);
        }
    }

    /**
     * Deletes the clan's donation data and derives it again from the stored raw snapshots.
     *
     * @throws IncompleteSnapshotsException if the data was derived from a snapshot that is no longer
     *     stored, or never was; nothing is deleted then
     */
    @Transactional
    public void recompute(Tag clanTag) {
        Optional<Long> clanId = directory.knownClanId(clanTag);
        clanId.flatMap(repository::earliestObservation).ifPresent(history::requireSnapshotsSince);
        clanId.ifPresent(repository::deleteClan);
        history.forEachClanSnapshot(clanTag, Instant.EPOCH, clock.instant(), this::process);
        log.info("Recomputed the donations of clan {}", clanTag);
    }

    private Optional<ClanMembers> parse(ClanSnapshotStored snapshot) {
        try {
            return ClanMembers.parse(json.readTree(snapshot.payload()));
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }
}
