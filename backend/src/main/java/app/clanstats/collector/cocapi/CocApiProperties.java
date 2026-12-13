package app.clanstats.collector.cocapi;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the Clash of Clans API client ({@code clanstats.coc-api}). The keys come only from
 * the {@code CLANSTATS_COC_API_KEYS} environment variable and are never part of {@link #toString()}.
 *
 * @param baseUrl API base URL
 * @param keys API keys; requests are spread over all of them
 * @param requestsPerSecond sustained request rate per key
 * @param burst requests per key that may be sent at once
 * @param connectTimeout timeout for opening a connection
 * @param requestTimeout timeout for a complete request
 * @param throttleBackoff how long a throttled key is paused if the API does not say
 */
@ConfigurationProperties("clanstats.coc-api")
record CocApiProperties(
        URI baseUrl,
        List<String> keys,
        double requestsPerSecond,
        int burst,
        Duration connectTimeout,
        Duration requestTimeout,
        Duration throttleBackoff) {

    CocApiProperties {
        keys = keys.stream().map(String::strip).filter(key -> !key.isEmpty()).toList();
    }

    List<ApiKey> apiKeys() {
        return IntStream.range(0, keys.size())
                .mapToObj(i -> new ApiKey(i + 1, keys.get(i)))
                .toList();
    }

    @Override
    public String toString() {
        return "CocApiProperties[baseUrl=" + baseUrl + ", keys=" + keys.size() + ", requestsPerSecond="
                + requestsPerSecond + ", burst=" + burst + ", connectTimeout=" + connectTimeout
                + ", requestTimeout=" + requestTimeout + ", throttleBackoff=" + throttleBackoff + "]";
    }
}
