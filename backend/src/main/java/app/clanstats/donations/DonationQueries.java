package app.clanstats.donations;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Read access to donations for the HTTP API. Periods are half-open: {@code [from, to)}. */
public interface DonationQueries {

    record MemberDonationsView(Tag playerTag, String playerName, long donated, long received) {}

    /** Donations in a clan; members by donated, then received troops, then name. */
    record ClanDonationsView(Instant from, Instant to, List<MemberDonationsView> members) {}

    /** A donation season of a clan; the current season has no end. */
    record SeasonView(Instant start, @Nullable Instant end) {}

    /** A player's donations on one day (UTC). */
    record DayView(LocalDate date, long donated, long received) {}

    /**
     * Donations of the clan's current members and of everyone else who donated or received troops in
     * the clan in the period.
     *
     * @return empty if the clan is unknown
     */
    Optional<ClanDonationsView> clanDonations(Tag clanTag, Instant from, Instant to);

    /** The start of the clan's season at {@code at}, if one was recorded. */
    Optional<Instant> seasonStart(Tag clanTag, Instant at);

    /** The clan's seasons, newest first. */
    List<SeasonView> seasons(Tag clanTag);

    /** The player's donations per day in the period, in all clans, only days with donations. */
    List<DayView> playerDays(Tag playerTag, Instant from, Instant to);
}
