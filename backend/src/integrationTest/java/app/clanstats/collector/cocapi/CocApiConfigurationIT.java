package app.clanstats.collector.cocapi;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

class CocApiConfigurationIT {

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(CocApiConfiguration.class)
            .withBean(Clock.class, Clock::systemUTC)
            .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
            .withBean(MeterRegistry.class, SimpleMeterRegistry::new)
            .withPropertyValues(
                    "clanstats.coc-api.base-url=https://api.example.test/v1",
                    "clanstats.coc-api.requests-per-second=10",
                    "clanstats.coc-api.burst=10",
                    "clanstats.coc-api.connect-timeout=5s",
                    "clanstats.coc-api.request-timeout=10s",
                    "clanstats.coc-api.throttle-backoff=30s");

    @Test
    void withoutKeys_noClientIsCreated() {
        context.withPropertyValues("clanstats.coc-api.keys=")
                .run(started -> assertThat(started).doesNotHaveBean(CocApiClient.class));
    }

    @Test
    void withKeys_theClientIsCreated() {
        context.withPropertyValues("clanstats.coc-api.keys=first-secret, second-secret")
                .run(started -> {
                    assertThat(started).hasSingleBean(CocApiClient.class);
                    assertThat(started.getBean(CocApiProperties.class).apiKeys())
                            .extracting(ApiKey::index)
                            .containsExactly(1, 2);
                });
    }

    @Test
    void withKeys_theRemainingRateBudgetIsAMetric() {
        context.withPropertyValues("clanstats.coc-api.keys=first-secret, second-secret")
                .run(started -> assertThat(started.getBean(MeterRegistry.class)
                                .get("clanstats.coc.api.requests.available")
                                .gauge()
                                .value())
                        .isEqualTo(20.0));
    }

    @Test
    void properties_neverShowTheKeys() {
        context.withPropertyValues("clanstats.coc-api.keys=first-secret")
                .run(started -> assertThat(
                                started.getBean(CocApiProperties.class).toString())
                        .doesNotContain("secret")
                        .contains("keys=1"));
    }

    @Test
    void applicationConfiguration_readsTheKeysOnlyFromTheEnvironment() throws Exception {
        var yaml = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yaml"))
                .getFirst();

        assertThat(yaml.getProperty("clanstats.coc-api.keys")).hasToString("${CLANSTATS_COC_API_KEYS:}");
    }
}
