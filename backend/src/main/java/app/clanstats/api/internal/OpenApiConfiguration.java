package app.clanstats.api.internal;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    private static final String PROBLEM = "Problem";

    /** Static metadata, so the generated contract does not depend on where it is generated. */
    @Bean
    OpenAPI clanStatsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("ClanStats API")
                        .version("v1")
                        .description("Clash of Clans clan and player statistics. Errors are RFC 9457 problem"
                                + " details; timestamps are ISO 8601 in UTC; lists use limit and cursor.")
                        .license(new License().name("AGPL-3.0").identifier("AGPL-3.0-only")))
                .servers(List.of(new Server().url("/")));
    }

    /** Marks required and nullable response properties from the response records. */
    @Bean
    OpenApiCustomizer schemaNullability() {
        return SchemaNullability::apply;
    }

    /** Documents the problem detail responses that every operation can return. */
    @Bean
    OpenApiCustomizer problemResponses() {
        return openApi -> {
            openApi.getComponents().addSchemas(PROBLEM, problemSchema());
            var content = new Content()
                    .addMediaType(
                            "application/problem+json",
                            new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM)));
            openApi.getPaths()
                    .values()
                    .forEach(path -> path.readOperations()
                            .forEach(operation -> operation
                                    .getResponses()
                                    .addApiResponse(
                                            "4XX",
                                            new ApiResponse()
                                                    .description("Client error")
                                                    .content(content))
                                    .addApiResponse(
                                            "5XX",
                                            new ApiResponse()
                                                    .description("Server error")
                                                    .content(content))));
        };
    }

    private static Schema<?> problemSchema() {
        return new ObjectSchema()
                .description("RFC 9457 problem details")
                .addProperty("type", new StringSchema().format("uri"))
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema())
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema().format("uri-reference"))
                .addProperty("correlationId", new StringSchema().description("Identifies the request in logs"));
    }
}
