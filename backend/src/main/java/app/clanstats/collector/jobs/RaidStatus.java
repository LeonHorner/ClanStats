package app.clanstats.collector.jobs;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** The parts of a Raid Weekends response that decide when to fetch it next. */
record RaidStatus(boolean ongoing, @Nullable Instant endTime) {}
