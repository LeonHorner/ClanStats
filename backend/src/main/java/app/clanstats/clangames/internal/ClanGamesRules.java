package app.clanstats.clangames.internal;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Rules that turn observations of a player's lifetime Clan Games counter into event results.
 *
 * <p>The counter only grows during Clan Games. An observation shortly before an event starts is
 * therefore an exact baseline; without one, the first observation during the event becomes the
 * baseline and points earned before it are not credited. Observations during the event and within
 * the settle window after its end update the latest value. Merging is independent of the order of
 * observations, so results can be recomputed from raw snapshots.
 */
final class ClanGamesRules {

    record Event(long id, Instant start, Instant end, int pointsCap) {}

    record Observation(long value, Instant at) {}

    /** Points are {@code min(latest - baseline, cap)}. */
    record Result(Observation baseline, Observation latest, int points) {}

    enum Phase {
        /** Before the event started: a candidate for an exact baseline. */
        BEFORE_START,
        /** During the event or its settle window. */
        COUNTING
    }

    record Assignment(Event event, Phase phase) {}

    private final Duration baselineWindow;
    private final Duration settleWindow;

    /**
     * @param baselineWindow how long before an event an observation still serves as its baseline
     * @param settleWindow how long after an event observations still count as its final value
     */
    ClanGamesRules(Duration baselineWindow, Duration settleWindow) {
        this.baselineWindow = baselineWindow;
        this.settleWindow = settleWindow;
    }

    /** The events an observation at {@code at} belongs to, in event order. */
    List<Assignment> assign(List<Event> events, Instant at) {
        List<Event> sorted =
                events.stream().sorted(Comparator.comparing(Event::start)).toList();
        List<Assignment> assignments = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            Event event = sorted.get(i);
            @Nullable Event previous = i > 0 ? sorted.get(i - 1) : null;
            @Nullable Event next = i + 1 < sorted.size() ? sorted.get(i + 1) : null;
            if (counts(event, next, at)) {
                assignments.add(new Assignment(event, Phase.COUNTING));
            } else if (isBaselineCandidate(event, previous, at)) {
                assignments.add(new Assignment(event, Phase.BEFORE_START));
            }
        }
        return assignments;
    }

    private boolean counts(Event event, @Nullable Event next, Instant at) {
        Instant countUntil = event.end().plus(settleWindow);
        if (next != null && next.start().isBefore(countUntil)) {
            countUntil = next.start();
        }
        return !at.isBefore(event.start()) && at.isBefore(countUntil);
    }

    private boolean isBaselineCandidate(Event event, @Nullable Event previous, Instant at) {
        boolean beforeStart =
                at.isBefore(event.start()) && !at.isBefore(event.start().minus(baselineWindow));
        boolean afterPrevious = previous == null || !at.isBefore(previous.end());
        return beforeStart && afterPrevious;
    }

    /**
     * Merges an observation into the current result.
     *
     * @return the new result, or empty if the observation contradicts the known values (a counter
     *     that decreased); such observations are ignored instead of being counted
     */
    Optional<Result> merge(Event event, @Nullable Result current, Observation observation, Phase phase) {
        if (current == null) {
            return Optional.of(new Result(observation, observation, 0));
        }
        if (!consistent(current, observation)) {
            return Optional.empty();
        }
        Observation baseline = baseline(event, current.baseline(), observation, phase);
        Observation latest = later(current.latest(), observation);
        long gained = latest.value() - baseline.value();
        int points = (int) Math.min(gained, event.pointsCap());
        return Optional.of(new Result(baseline, latest, points));
    }

    private static Observation baseline(Event event, Observation current, Observation observation, Phase phase) {
        boolean currentBeforeStart = current.at().isBefore(event.start());
        if (phase == Phase.BEFORE_START) {
            // The newest observation before the start is the most exact baseline.
            return currentBeforeStart ? later(current, observation) : observation;
        }
        // Without an observation before the start, the earliest one during the event is the baseline.
        return currentBeforeStart ? current : earlier(current, observation);
    }

    /** The counter never decreases: older observations must not be higher, newer ones not lower. */
    private static boolean consistent(Result current, Observation observation) {
        for (Observation known : List.of(current.baseline(), current.latest())) {
            if (observation.at().isAfter(known.at()) && observation.value() < known.value()) {
                return false;
            }
            if (observation.at().isBefore(known.at()) && observation.value() > known.value()) {
                return false;
            }
        }
        return true;
    }

    private static Observation later(Observation a, Observation b) {
        return b.at().isAfter(a.at()) ? b : a;
    }

    private static Observation earlier(Observation a, Observation b) {
        return b.at().isBefore(a.at()) ? b : a;
    }
}
