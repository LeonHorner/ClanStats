package app.clanstats.collector.cocapi;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** {@link HttpTransport} based on the JDK HTTP client. */
final class JdkHttpTransport implements HttpTransport {

    private final HttpClient client;
    private final Duration requestTimeout;

    JdkHttpTransport(Duration connectTimeout, Duration requestTimeout) {
        this.client = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.requestTimeout = requestTimeout;
    }

    @Override
    public RawResponse get(URI uri, Map<String, String> headers) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(uri).timeout(requestTimeout).GET();
        headers.forEach(request::header);
        HttpResponse<String> response =
                client.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new RawResponse(
                response.statusCode(), firstValues(response.headers().map()), response.body());
    }

    private static Map<String, String> firstValues(Map<String, List<String>> headers) {
        var result = new LinkedHashMap<String, String>();
        headers.forEach((name, values) -> {
            if (!values.isEmpty()) {
                result.putIfAbsent(name.toLowerCase(Locale.ROOT), values.getFirst());
            }
        });
        return result;
    }
}
