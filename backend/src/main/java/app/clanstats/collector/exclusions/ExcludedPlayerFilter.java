package app.clanstats.collector.exclusions;

import app.clanstats.coc.JsonValues;
import app.clanstats.coc.Tag;
import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Removes excluded players from an API response, in place:
 *
 * <ul>
 *   <li>their entries in member lists ({@code memberList}, {@code members}), with everything nested
 *       in them such as their own attacks;
 *   <li>references from other players' data ({@code attackerTag}, {@code defenderTag} and
 *       {@code attacker} or {@code defender} objects) are replaced by {@link Tag#REMOVED_PLAYER}, so
 *       the other player's result stays complete.
 * </ul>
 *
 * The rules apply at every depth, so they cover clan, war, league group and Raid Weekend responses.
 */
public final class ExcludedPlayerFilter {

    private static final Set<String> MEMBER_LISTS = Set.of("memberList", "members");
    private static final Set<String> PLAYER_REFERENCES = Set.of("attackerTag", "defenderTag");
    private static final Set<String> PLAYER_OBJECTS = Set.of("attacker", "defender");

    private ExcludedPlayerFilter() {}

    /** Returns whether the response contained an excluded player. */
    public static boolean remove(JsonNode response, Set<Tag> excluded) {
        if (excluded.isEmpty()) {
            return false;
        }
        return visit(response, excluded);
    }

    private static boolean visit(JsonNode node, Set<Tag> excluded) {
        boolean changed = false;
        if (node instanceof ObjectNode object) {
            for (Map.Entry<String, JsonNode> field : List.copyOf(object.properties())) {
                changed |= filterField(object, field.getKey(), field.getValue(), excluded);
            }
        }
        for (JsonNode child : node) {
            changed |= visit(child, excluded);
        }
        return changed;
    }

    private static boolean filterField(ObjectNode parent, String name, JsonNode value, Set<Tag> excluded) {
        if (MEMBER_LISTS.contains(name) && value instanceof ArrayNode members) {
            int before = members.size();
            members.removeIf(member -> isExcluded(member.path("tag"), excluded));
            return members.size() < before;
        }
        if (PLAYER_REFERENCES.contains(name) && isExcluded(value, excluded)) {
            parent.put(name, Tag.REMOVED_PLAYER.value());
            return true;
        }
        if (PLAYER_OBJECTS.contains(name) && isExcluded(value.path("tag"), excluded)) {
            parent.putObject(name).put("tag", Tag.REMOVED_PLAYER.value());
            return true;
        }
        return false;
    }

    private static boolean isExcluded(JsonNode tag, Set<Tag> excluded) {
        return JsonValues.tag(tag).filter(excluded::contains).isPresent();
    }
}
