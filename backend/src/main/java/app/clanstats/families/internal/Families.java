package app.clanstats.families.internal;

import app.clanstats.coc.Tag;
import app.clanstats.families.FamilyQueries.FamilyView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The configured clan families, validated: unique ids, at least one clan each, every clan in one family at most. */
final class Families {

    private final List<FamilyView> families;

    private Families(List<FamilyView> families) {
        this.families = List.copyOf(families);
    }

    /** @throws IllegalArgumentException with all problems of the configuration */
    static Families of(List<FamiliesProperties.FamilyProperties> configured) {
        List<String> problems = new ArrayList<>();
        List<FamilyView> families = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        Map<Tag, String> familyOfClan = new HashMap<>();
        for (var family : configured) {
            String id = family.id() == null ? "" : family.id();
            if (!isValidId(id)) {
                problems.add("Family id '" + id + "' must consist of lower-case letters, digits and hyphens");
            } else if (!ids.add(id)) {
                problems.add("Family id '" + id + "' is used twice");
            }
            String name = family.name() == null ? "" : family.name().strip();
            if (name.isEmpty()) {
                problems.add("Family '" + id + "' needs a name");
            }
            List<String> configuredClans = family.clans() == null ? List.of() : family.clans();
            List<Tag> clans = new ArrayList<>();
            for (String clan : configuredClans) {
                try {
                    Tag tag = Tag.parse(clan);
                    String other = familyOfClan.putIfAbsent(tag, id);
                    if (other != null) {
                        problems.add("Clan " + tag + " is in families '" + other + "' and '" + id + "'");
                    } else {
                        clans.add(tag);
                    }
                } catch (IllegalArgumentException e) {
                    problems.add("Family '" + id + "' lists an invalid clan tag '" + clan + "'");
                }
            }
            if (configuredClans.isEmpty()) {
                problems.add("Family '" + id + "' needs at least one clan");
            }
            families.add(new FamilyView(id, name, clans));
        }
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException("Invalid clan families: " + String.join("; ", problems));
        }
        return new Families(families);
    }

    List<FamilyView> all() {
        return families;
    }

    Optional<FamilyView> byId(String id) {
        return families.stream().filter(family -> family.id().equals(id)).findFirst();
    }

    /**
     * Lower-case letters, digits and single hyphens between them. Checked without a regular
     * expression, whose repeated group would recurse once per hyphen.
     */
    private static boolean isValidId(String id) {
        if (id.isEmpty() || id.startsWith("-") || id.endsWith("-") || id.contains("--")) {
            return false;
        }
        return id.chars().allMatch(c -> (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-');
    }
}
