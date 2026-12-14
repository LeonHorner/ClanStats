package app.clanstats.coc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import tools.jackson.databind.JsonNode;

/**
 * Reads single values from API responses. Missing values and values of the wrong type are empty,
 * so callers decide how to treat incomplete data instead of failing.
 */
public final class JsonValues {

    private JsonValues() {}

    public static Optional<String> string(JsonNode node) {
        return node.isString() ? Optional.of(node.asString()) : Optional.empty();
    }

    public static OptionalInt integer(JsonNode node) {
        return node.isIntegralNumber() && node.canConvertToInt() ? OptionalInt.of(node.asInt()) : OptionalInt.empty();
    }

    public static Optional<BigDecimal> decimal(JsonNode node) {
        return node.isNumber() ? Optional.of(node.decimalValue()) : Optional.empty();
    }

    public static Optional<Tag> tag(JsonNode node) {
        return string(node).flatMap(value -> {
            try {
                return Optional.of(new Tag(value));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        });
    }

    public static Optional<Instant> timestamp(JsonNode node) {
        return string(node).flatMap(CocTimestamps::parse);
    }
}
