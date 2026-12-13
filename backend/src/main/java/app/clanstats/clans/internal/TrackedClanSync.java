package app.clanstats.clans.internal;

import app.clanstats.coc.Tag;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Synchronizes the configured clan tags ({@code CLANSTATS_TRACKED_CLANS}) into {@code tracked_clans}. */
final class TrackedClanSync {

    enum Status {
        ACTIVE,
        INACTIVE
    }

    record TrackedClan(Tag tag, Status status) {}

    /** Changes that make the stored tracked clans match the configuration. */
    record Plan(List<Tag> toAdd, List<Tag> toActivate, List<Tag> toDeactivate) {}

    private TrackedClanSync() {}

    static Plan plan(Collection<Tag> configured, Collection<TrackedClan> existing) {
        Map<Tag, Status> stored = existing.stream().collect(Collectors.toMap(TrackedClan::tag, TrackedClan::status));
        List<Tag> toAdd =
                configured.stream().filter(tag -> !stored.containsKey(tag)).toList();
        List<Tag> toActivate = configured.stream()
                .filter(tag -> stored.get(tag) == Status.INACTIVE)
                .toList();
        List<Tag> toDeactivate = existing.stream()
                .filter(clan -> clan.status() == Status.ACTIVE && !configured.contains(clan.tag()))
                .map(TrackedClan::tag)
                .toList();
        return new Plan(toAdd, toActivate, toDeactivate);
    }

    /** Parses the configured entries; blank entries are ignored, invalid ones fail the startup. */
    static List<Tag> configuredTags(List<String> entries) {
        return entries.stream()
                .filter(entry -> !entry.isBlank())
                .map(TrackedClanSync::parse)
                .collect(Collectors.toCollection(LinkedHashSet::new))
                .stream()
                .toList();
    }

    private static Tag parse(String entry) {
        try {
            return Tag.parse(entry);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "CLANSTATS_TRACKED_CLANS contains an invalid clan tag: '" + entry.strip() + "'", e);
        }
    }
}
