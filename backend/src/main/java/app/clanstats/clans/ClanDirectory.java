package app.clanstats.clans;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Identifiers of clans and players for other modules. Creates missing entries and updates names
 * only with newer observations, so callers do not depend on the order in which snapshots are
 * processed.
 */
public interface ClanDirectory {

    /** The id of the clan, created or updated with the observed name and badge. */
    long clanId(Tag tag, String name, @Nullable String badgeUrl, Instant observedAt);

    /** The id of the clan if it is known, without creating it. */
    Optional<Long> knownClanId(Tag tag);

    /** The id of the player, created or updated with the observed name and town hall level. */
    long playerId(Tag tag, String name, int townHallLevel, Instant observedAt);
}
