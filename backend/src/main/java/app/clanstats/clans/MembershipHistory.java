package app.clanstats.clans;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Clan memberships over time, for modules that judge players by their membership at a moment. */
public interface MembershipHistory {

    /**
     * The players who were members of the clan at {@code at}.
     *
     * @return empty if the clan's members had not been observed yet at that time, so membership is
     *     unknown rather than empty
     */
    Optional<Set<Tag>> membersAt(Tag clanTag, Instant at);

    /**
     * When players joined the clan after {@code from} and up to {@code to}: the first join of each
     * player in that period.
     */
    Map<Tag, Instant> joinedBetween(Tag clanTag, Instant from, Instant to);
}
