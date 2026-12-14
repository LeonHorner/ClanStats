package app.clanstats.api.internal;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Derives required and nullable properties of response schemas from the JSpecify annotations of
 * the response records: components without {@code @Nullable} are required, components with it
 * also accept {@code null}. Clients generated from the contract thereby get exact types.
 */
final class SchemaNullability {

    private static final Map<String, Class<?>> RESPONSES = Arrays.stream(ApiResponses.class.getDeclaredClasses())
            .filter(Class::isRecord)
            .collect(Collectors.toMap(Class::getSimpleName, Function.identity()));

    private SchemaNullability() {}

    static void apply(OpenAPI openApi) {
        var components = openApi.getComponents();
        if (components == null || components.getSchemas() == null) {
            return;
        }
        components.getSchemas().forEach((name, schema) -> {
            Class<?> type = type(name);
            if (type != null) {
                apply(schema, type);
            }
        });
    }

    private static @Nullable Class<?> type(String schemaName) {
        Class<?> response = RESPONSES.get(schemaName);
        if (response != null) {
            return response;
        }
        return schemaName.startsWith("Page") && RESPONSES.containsKey(schemaName.substring(4)) ? Page.class : null;
    }

    private static void apply(Schema<?> schema, Class<?> type) {
        var properties = schema.getProperties();
        if (properties == null) {
            return;
        }
        List<String> required = new ArrayList<>();
        for (RecordComponent component : type.getRecordComponents()) {
            Schema<?> property = properties.get(component.getName());
            if (property == null) {
                continue;
            }
            if (nullable(component)) {
                properties.put(component.getName(), orNull(property));
            } else {
                required.add(component.getName());
            }
        }
        schema.setRequired(required);
    }

    private static boolean nullable(RecordComponent component) {
        return component.getAnnotatedType().isAnnotationPresent(Nullable.class);
    }

    @SuppressWarnings({"rawtypes", "unchecked"}) // The swagger model uses raw Schema types.
    private static Schema orNull(Schema property) {
        if (property.get$ref() != null) {
            return new Schema<>()
                    .oneOf(List.of(new Schema<>().$ref(property.get$ref()), new Schema<>().types(Set.of("null"))));
        }
        Set<String> types = new HashSet<>(property.getTypes() == null ? Set.of() : property.getTypes());
        if (property.getType() != null) {
            types.add(property.getType());
        }
        types.add("null");
        property.setTypes(types);
        if (property.getEnum() != null && !property.getEnum().contains(null)) {
            // An enumeration restricts the value, so null must be one of its values too.
            List values = new ArrayList<>(property.getEnum());
            values.add(null);
            property.setEnum(values);
        }
        return property;
    }
}
