package app.clanstats.clans.internal;

import java.util.Locale;

/** A member's role in a clan, stored in {@code snake_case}. */
enum Role {
    MEMBER("member"),
    ELDER("elder"),
    CO_LEADER("co_leader"),
    LEADER("leader");

    private final String value;

    Role(String value) {
        this.value = value;
    }

    String value() {
        return value;
    }

    static Role of(String value) {
        for (Role role : values()) {
            if (role.value.equals(value)) {
                return role;
            }
        }
        throw new IllegalArgumentException("Unknown role " + value);
    }

    /**
     * Parses observed ({@code coLeader}) and documented ({@code COLEADER}) spellings. The API calls
     * elders {@code admin}. Unknown values count as {@code member}.
     */
    static Role parse(String apiValue) {
        return switch (apiValue.replace("_", "").toLowerCase(Locale.ROOT)) {
            case "admin", "elder" -> ELDER;
            case "coleader" -> CO_LEADER;
            case "leader" -> LEADER;
            default -> MEMBER;
        };
    }
}
