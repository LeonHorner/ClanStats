package app.clanstats;

import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Correlation identifiers that link the log entries of one request or job. */
public final class CorrelationIds {

    /** Key of the correlation identifier in the logging context (MDC) and in structured logs. */
    public static final String MDC_KEY = "correlationId";

    /** HTTP header that carries the correlation identifier of a request and its response. */
    public static final String HEADER = "X-Correlation-Id";

    // Restricts identifiers taken from clients to characters that are safe in logs and headers.
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    private CorrelationIds() {}

    /** Returns the incoming identifier if it is valid, otherwise a newly generated one. */
    static String resolve(@Nullable String incoming, Supplier<UUID> uuids) {
        if (incoming != null && VALID.matcher(incoming).matches()) {
            return incoming;
        }
        return uuids.get().toString();
    }
}
