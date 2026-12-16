package app.clanstats.collector.cocapi;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import tools.jackson.databind.json.JsonMapper;

/** Creates the Clash of Clans API client if at least one API key is configured. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CocApiProperties.class)
class CocApiConfiguration {

    private static final Logger log = LoggerFactory.getLogger(CocApiConfiguration.class);

    @Bean
    @Conditional(ApiKeysConfigured.class)
    CocApiClient cocApiClient(CocApiProperties properties, Clock clock, JsonMapper json, MeterRegistry meters) {
        var keys = new ApiKeyPool(properties.apiKeys(), properties.burst(), properties.requestsPerSecond(), clock);
        Gauge.builder("clanstats.coc.api.requests.available", keys, ApiKeyPool::available)
                .description("Requests that could be sent now without waiting, over all API keys")
                .register(meters);
        var transport = new JdkHttpTransport(properties.connectTimeout(), properties.requestTimeout());
        log.info(
                "Clash of Clans API client uses {} key(s)", properties.apiKeys().size());
        return new CocApiClient(
                properties.baseUrl(),
                keys,
                transport,
                duration -> Thread.sleep(duration),
                clock,
                properties.throttleBackoff(),
                json);
    }

    /** Matches if {@code clanstats.coc-api.keys} contains at least one non-blank key. */
    static final class ApiKeysConfigured implements Condition {

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return Binder.get(context.getEnvironment())
                    .bind("clanstats.coc-api.keys", Bindable.listOf(String.class))
                    .map(keys -> keys.stream().anyMatch(key -> !key.isBlank()))
                    .orElse(false);
        }
    }
}
