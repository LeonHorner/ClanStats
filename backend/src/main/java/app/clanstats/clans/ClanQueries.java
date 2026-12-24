package app.clanstats.clans;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Read access to clans, members and players for the HTTP API. */
public interface ClanQueries {

    /**
     * A clan with the number of its current members. A clan that is neither tracked nor formerly
     * tracked is only known from the data of others, for example as the new clan of a player.
     */
    record ClanView(
            Tag tag,
            String name,
            @Nullable String badgeUrl,
            int memberCount,
            boolean tracked,
            boolean formerlyTracked,
            Instant updatedAt) {}

    /** A current member of a clan; {@code role} is {@code member}, {@code elder}, {@code co_leader} or {@code leader}. */
    record MemberView(Tag tag, String name, String role, int townHallLevel, Instant joinedAt) {}

    /** A player with the clan they currently belong to, if any. */
    record PlayerView(
            Tag tag,
            String name,
            int townHallLevel,
            @Nullable CurrentClan clan,
            Instant updatedAt) {}

    record CurrentClan(Tag tag, String name, String role, Instant joinedAt) {}

    /** Active tracked clans whose data has been collected, by name. */
    List<ClanView> trackedClans();

    /** Active and formerly tracked clans whose data has been collected or imported, by name. */
    List<ClanView> trackedAndFormerClans();

    Optional<ClanView> clan(Tag tag);

    /** Current members by role (leader first), then name; empty if the clan is unknown. */
    Optional<List<MemberView>> members(Tag clanTag);

    Optional<PlayerView> player(Tag tag);
}
