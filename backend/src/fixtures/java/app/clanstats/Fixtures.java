package app.clanstats;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Reads synthetic API responses from {@code src/fixtures/resources/coc}. */
public final class Fixtures {

    private Fixtures() {}

    public static String read(String name) {
        try (var stream = Fixtures.class.getResourceAsStream("/coc/" + name)) {
            if (stream == null) {
                throw new IllegalArgumentException("Unknown fixture " + name);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
