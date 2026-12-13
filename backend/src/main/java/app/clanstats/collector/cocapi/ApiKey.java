package app.clanstats.collector.cocapi;

/**
 * A Clash of Clans API key, identified in logs by its position in the configuration. The secret is
 * never part of {@link #toString()}, so it cannot be logged by accident.
 */
record ApiKey(int index, String secret) {

    ApiKey {
        if (secret.isBlank()) {
            throw new IllegalArgumentException("API key " + index + " is blank");
        }
    }

    String authorizationHeader() {
        return "Bearer " + secret;
    }

    @Override
    public String toString() {
        return "ApiKey[" + index + "]";
    }
}
