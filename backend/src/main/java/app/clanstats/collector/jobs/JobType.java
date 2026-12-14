package app.clanstats.collector.jobs;

/** What a job fetches. Higher priorities are claimed first. */
enum JobType {
    /** A clan's current war; time-critical because attack details disappear after the war. */
    CURRENT_WAR("current_war", 30),
    /** A Clan War League war, by war tag; time-critical like the current war. */
    LEAGUE_WAR("league_war", 30),
    /** A clan's Clan War League group, which lists the war tags of each round. */
    LEAGUE_GROUP("league_group", 25),
    /** A clan with its member list. */
    CLAN("clan", 20),
    /** A clan's latest Raid Weekends; the API keeps them after the weekend. */
    CAPITAL_RAIDS("capital_raids", 15),
    /** A player with achievements. */
    PLAYER("player", 10);

    private final String value;
    private final int priority;

    JobType(String value, int priority) {
        this.value = value;
        this.priority = priority;
    }

    String value() {
        return value;
    }

    int priority() {
        return priority;
    }

    static JobType of(String value) {
        for (JobType type : values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown job type " + value);
    }
}
