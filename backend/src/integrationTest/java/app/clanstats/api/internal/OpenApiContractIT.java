package app.clanstats.api.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The committed OpenAPI contract ({@code api/openapi.json}) matches the code. Regenerate it with
 * {@code UPDATE_OPENAPI=true ./gradlew integrationTest --tests '*OpenApiContractIT'}.
 */
@SpringBootTest(properties = {"management.server.port=0", "springdoc.api-docs.enabled=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiContractIT {

    private static final Path CONTRACT = Path.of("..", "api", "openapi.json");

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .enable(JsonNodeFeature.WRITE_PROPERTIES_SORTED)
            .build();

    @Autowired
    private MockMvcTester mvc;

    @Test
    void committedContract_matchesTheCode() throws Exception {
        var response = mvc.get().uri("/v3/api-docs").exchange();
        String generated = normalize(response.getResponse().getContentAsString(StandardCharsets.UTF_8));

        if ("true".equals(System.getenv("UPDATE_OPENAPI"))) {
            Files.writeString(CONTRACT, generated, StandardCharsets.UTF_8);
        }

        assertThat(Files.exists(CONTRACT))
                .as("api/openapi.json is missing; generate it with UPDATE_OPENAPI=true")
                .isTrue();
        assertThat(Files.readString(CONTRACT, StandardCharsets.UTF_8))
                .as("api/openapi.json differs from the code; regenerate it with UPDATE_OPENAPI=true ./gradlew"
                        + " integrationTest --tests '*OpenApiContractIT' and commit it")
                .isEqualTo(generated);
    }

    private static String normalize(String json) {
        return JSON.writeValueAsString(JSON.readTree(json)) + "\n";
    }
}
