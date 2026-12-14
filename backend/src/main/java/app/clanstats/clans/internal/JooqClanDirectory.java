package app.clanstats.clans.internal;

import app.clanstats.clans.ClanDirectory;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
class JooqClanDirectory implements ClanDirectory {

    private final ClanRepository repository;

    JooqClanDirectory(ClanRepository repository) {
        this.repository = repository;
    }

    @Override
    public long clanId(Tag tag, String name, @Nullable String badgeUrl, Instant observedAt) {
        return repository.upsertClan(new ClanResponse(tag, name, badgeUrl, List.of()), observedAt);
    }

    @Override
    public Optional<Long> knownClanId(Tag tag) {
        return repository.clanId(tag);
    }

    @Override
    public long playerId(Tag tag, String name, int townHallLevel, Instant observedAt) {
        var ids =
                repository.upsertPlayers(List.of(new ClanRepository.PlayerData(tag, name, townHallLevel)), observedAt);
        return Objects.requireNonNull(ids.get(tag), "player was just stored");
    }
}
