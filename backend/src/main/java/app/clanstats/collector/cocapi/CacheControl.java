package app.clanstats.collector.cocapi;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Reads the {@code Cache-Control} response header. */
final class CacheControl {

    private static final Pattern COMMA = Pattern.compile(",");
    private static final Pattern MAX_AGE = Pattern.compile("max-age=(\\d{1,9})");

    private CacheControl() {}

    /** Returns the {@code max-age} directive, or empty if the header has no valid one. */
    static Optional<Duration> maxAge(@Nullable String header) {
        if (header == null) {
            return Optional.empty();
        }
        return COMMA.splitAsStream(header)
                .map(directive -> MAX_AGE.matcher(directive.strip().toLowerCase(Locale.ROOT)))
                .filter(Matcher::matches)
                .map(matcher -> Duration.ofSeconds(Long.parseLong(matcher.group(1))))
                .findFirst();
    }
}
