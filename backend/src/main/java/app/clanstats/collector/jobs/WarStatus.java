package app.clanstats.collector.jobs;

import app.clanstats.coc.WarState;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** The parts of a current war response that decide when to fetch it next. */
record WarStatus(
        WarState state,
        @Nullable Instant startTime,
        @Nullable Instant endTime) {}
