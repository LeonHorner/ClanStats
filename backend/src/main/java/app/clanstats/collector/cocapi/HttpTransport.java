package app.clanstats.collector.cocapi;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Sends HTTP GET requests. Separates the client's logic from the HTTP library. */
interface HttpTransport {

    /**
     * A received response. Header names are lower case. {@link #toString()} omits the body, which can
     * be large.
     */
    record RawResponse(int status, Map<String, String> headers, String body) {

        @Nullable
        String header(String name) {
            return headers.get(name.toLowerCase(Locale.ROOT));
        }

        @Override
        public String toString() {
            return "RawResponse[status=" + status + "]";
        }
    }

    /**
     * Sends a GET request.
     *
     * @throws java.net.http.HttpTimeoutException if the request timed out
     * @throws IOException on other network failures
     */
    RawResponse get(URI uri, Map<String, String> headers) throws IOException, InterruptedException;
}
