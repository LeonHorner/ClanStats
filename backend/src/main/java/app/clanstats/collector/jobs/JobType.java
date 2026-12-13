package app.clanstats.collector.jobs;

/** What a job fetches. Higher priorities are claimed first. */
enum JobType {
    /** A clan's current war; time-critical because attack details disappear after the war. */
    CURRENT_WAR("current_war", 30),
    /** A clan with its member list. */
    CLAN("clan", 20),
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
