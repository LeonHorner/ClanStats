package app.clanstats.collector.jobs;

import app.clanstats.coc.Tag;

/** Generates distinct valid tags for tests. */
final class TestTags {

    private static final String CHARACTERS = "0289PYLQGRJCUV";

    private TestTags() {}

    /** A unique tag for every non-negative number (base 14 over the tag characters). */
    static Tag of(int number) {
        var value = new StringBuilder();
        int rest = number;
        do {
            value.append(CHARACTERS.charAt(rest % CHARACTERS.length()));
            rest /= CHARACTERS.length();
        } while (rest > 0);
        return new Tag("#P" + value);
    }
}
