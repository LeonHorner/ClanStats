package app.clanstats.wars.internal;

/** The side of a war from the perspective of a tracked clan, stored in lower case. */
enum Side {
    CLAN("clan"),
    OPPONENT("opponent");

    private final String value;

    Side(String value) {
        this.value = value;
    }

    String value() {
        return value;
    }
}
