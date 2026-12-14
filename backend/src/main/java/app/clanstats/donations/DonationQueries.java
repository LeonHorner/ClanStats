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

    /**
     * A donation season of a clan: a calendar month (UTC) until the game's reset schedule is verified;
     * the current season has no end.
     */
    record SeasonView(Instant start, @Nullable Instant end) {}

    /** Donations in one bucket of a history, starting at {@code start}. */
    record BucketView(Instant start, long donated, long received) {}

    /** A player's donations on one day (UTC). */
    record DayView(LocalDate date, long donated, long received) {}

    /**
     * Donations of the clan's current members and of everyone else who donated or received troops in
     * the clan in the period.
     *
     * @return empty if the clan is unknown
     */
    Optional<ClanDonationsView> clanDonations(Tag clanTag, Instant from, Instant to);

    /** The current season and the earlier seasons with donations in the clan, newest first. */
    List<SeasonView> seasons(Tag clanTag);

    /** The player's donations per day in the period, in all clans, only days with donations. */
    List<DayView> playerDays(Tag playerTag, Instant from, Instant to);

    /**
     * The player's donations in every bucket that overlaps the period, in all clans; only gains in the
     * period count.
     *
     * @throws IllegalArgumentException if the period has more than {@code maxBuckets} buckets
     */
    List<BucketView> playerHistory(Tag playerTag, Instant from, Instant to, Interval interval, int maxBuckets);

    /**
     * The donations of all players of the clan in every bucket that overlaps the period.
     *
     * @return empty if the clan is unknown
     * @throws IllegalArgumentException if the period has more than {@code maxBuckets} buckets
     */
    Optional<List<BucketView>> clanHistory(Tag clanTag, Instant from, Instant to, Interval interval, int maxBuckets);
}
