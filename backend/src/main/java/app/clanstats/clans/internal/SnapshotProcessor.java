package app.clanstats.clans.internal;

import app.clanstats.coc.Tag;
import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.PlayerSnapshotStored;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Updates clans, players and memberships from stored API snapshots. Processing is idempotent, and a
 * snapshot older than the stored data of its clan is ignored, so events may be delivered again or
 * out of order.
 */
@Component
class SnapshotProcessor {

    private static final Logger log = LoggerFactory.getLogger(SnapshotProcessor.class);

    private final ClanRepository repository;
    private final JsonMapper json;

    SnapshotProcessor(ClanRepository repository, JsonMapper json) {
        this.repository = repository;
        this.json = json;
    }

    void process(ClanSnapshotStored snapshot) {
        var parsed = read(snapshot.payload()).flatMap(ClanResponse::parse);
        if (parsed.isEmpty()) {
            log.warn("Ignoring unreadable clan snapshot {}", snapshot.snapshotId());
            return;
        }
        ClanResponse clan = parsed.get();
        if (repository
                .clanUpdatedAt(clan.tag())
                .filter(stored -> stored.isAfter(snapshot.fetchedAt()))
                .isPresent()) {
            log.debug("Ignoring clan snapshot {} older than the stored data", snapshot.snapshotId());
            return;
        }
        long clanId = repository.upsertClan(clan, snapshot.fetchedAt());
        Map<Tag, Long> playerIds =
                repository.upsertPlayers(ClanRepository.players(clan.members()), snapshot.fetchedAt());
        var changes = MembershipChanges.between(repository.openMemberships(clanId), clan.members());
        repository.leave(clanId, ids(changes.left(), repository.playerIds(changes.left())), snapshot.fetchedAt());
        repository.join(clanId, roles(changes.joined(), playerIds), snapshot.fetchedAt());
        repository.changeRoles(clanId, roles(changes.roleChanged(), playerIds));
    }

    void process(PlayerSnapshotStored snapshot) {
        var parsed = read(snapshot.payload()).flatMap(PlayerResponse::parse);
        if (parsed.isEmpty()) {
            log.warn("Ignoring unreadable player snapshot {}", snapshot.snapshotId());
            return;
        }
        PlayerResponse player = parsed.get();
        repository.upsertPlayers(
                List.of(new ClanRepository.PlayerData(player.tag(), player.name(), player.townHallLevel())),
                snapshot.fetchedAt());
    }

    private Optional<JsonNode> read(String payload) {
        try {
            return Optional.of(json.readTree(payload));
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }

    private static List<Long> ids(List<Tag> tags, Map<Tag, Long> ids) {
        return tags.stream().map(ids::get).filter(Objects::nonNull).toList();
    }

    private static Map<Long, Role> roles(List<ClanResponse.Member> members, Map<Tag, Long> playerIds) {
        Map<Long, Role> roles = new HashMap<>();
        for (ClanResponse.Member member : members) {
            Long id = playerIds.get(member.tag());
            if (id != null) {
                roles.put(id, member.role());
            }
        }
        return roles;
    }
}
