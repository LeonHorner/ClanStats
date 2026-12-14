package app.clanstats.api.internal;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class SchemaNullabilityTest {

    private static Schema<?> property(Schema<?> schema, String name) {
        return Objects.requireNonNull(
                Objects.requireNonNull(schema.getProperties()).get(name), name);
    }

    private static @Nullable List<String> required(Schema<?> schema) {
        return schema.getRequired();
    }

    private static OpenAPI withSchema(String name, Schema<?> schema) {
        return new OpenAPI().components(new Components().addSchemas(name, schema));
    }

    @Test
    void nonNullComponents_areRequired_nullableOnesAcceptNull() {
        var schema = new ObjectSchema()
                .addProperty("tag", new StringSchema())
                .addProperty("name", new StringSchema())
                .addProperty("badgeUrl", new StringSchema())
                .addProperty("memberCount", new IntegerSchema());
        var openApi = withSchema("ClanSummaryResponse", schema);

        SchemaNullability.apply(openApi);

        assertThat(required(schema)).containsExactlyInAnyOrder("tag", "name", "memberCount");
        assertThat(property(schema, "badgeUrl").getTypes()).contains("null");
        assertThat(property(schema, "tag").getTypes()).doesNotContain("null");
    }

    @Test
    void nullableEnumerations_alsoListNull() {
        var status = new StringSchema();
        status.setEnum(new ArrayList<>(List.of("reached", "missed")));
        var schema = new ObjectSchema().addProperty("tag", new StringSchema()).addProperty("targetStatus", status);
        var openApi = withSchema("ClanGamesResultResponse", schema);

        SchemaNullability.apply(openApi);

        List<Object> values = new ArrayList<>(
                Objects.requireNonNull(property(schema, "targetStatus").getEnum()));
        assertThat(values).hasSize(3).containsNull().contains("reached", "missed");
    }

    @Test
    void nullableReferences_becomeAReferenceOrNull() {
        var schema = new ObjectSchema()
                .addProperty("tag", new StringSchema())
                .addProperty("clan", new Schema<>().$ref("#/components/schemas/PlayerClanResponse"));
        var openApi = withSchema("PlayerResponse", schema);

        SchemaNullability.apply(openApi);

        Schema<?> clan = property(schema, "clan");
        assertThat(clan.get$ref()).isNull();
        List<Schema<?>> alternatives = new ArrayList<>();
        for (Schema<?> alternative : Objects.requireNonNull(clan.getOneOf())) {
            alternatives.add(alternative);
        }
        assertThat(alternatives).hasSize(2);
        assertThat(alternatives.get(0).get$ref()).isEqualTo("#/components/schemas/PlayerClanResponse");
        Set<String> nullType = alternatives.get(1).getTypes();
        assertThat(nullType).containsExactly("null");
    }

    @Test
    void pages_requireTheirItemsAndMayHaveNoNextCursor() {
        var schema = new ObjectSchema()
                .addProperty("items", new Schema<>().types(Set.of("array")))
                .addProperty("nextCursor", new StringSchema());
        var openApi = withSchema("PageWarResponse", schema);

        SchemaNullability.apply(openApi);

        assertThat(required(schema)).containsExactly("items");
        assertThat(property(schema, "nextCursor").getTypes()).contains("null");
    }

    @Test
    void unknownSchemas_areLeftAlone() {
        var schema = new ObjectSchema().addProperty("detail", new StringSchema());
        var openApi = withSchema("Problem", schema);

        SchemaNullability.apply(openApi);

        assertThat(required(schema)).isNull();
    }
}
