package app.clanstats.collector;

import java.time.Instant;
import java.util.List;

/**
 * Periods in which players are fetched more often, for example Clan Games events. Implemented by
 * the modules that know the game calendar; without an implementation, no period is intensive.
 */
public interface CollectionCalendar {

    /** Returns the intensive periods that overlap {@code [from, to)}, in any order. */
    List<TimeWindow> intensiveWindows(Instant from, Instant to);
}
