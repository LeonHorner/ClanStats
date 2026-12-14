package app.clanstats.donations;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Donation seasons are calendar months (UTC) until the game's reset schedule has been derived from
 * the raw snapshots.
 */
public final class DonationSeasons {

    private DonationSeasons() {}

    /** The first day of the month that contains {@code at}. */
    public static LocalDate monthOf(Instant at) {
        return LocalDate.ofInstant(at, ZoneOffset.UTC).withDayOfMonth(1);
    }

    /** The start of the season beginning on {@code firstDay}. */
    public static Instant start(LocalDate firstDay) {
        return firstDay.atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    /** The start of the season that contains the instant just before {@code end}. */
    public static Instant startBefore(Instant end) {
        return start(monthOf(end.minusNanos(1)));
    }
}
