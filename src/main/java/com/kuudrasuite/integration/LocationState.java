package com.kuudrasuite.integration;

import java.util.Locale;

/**
 * Snapshot of where the player is on Hypixel, taken from the Mod API
 * location event. Empty strings mean "not provided".
 */
public record LocationState(String serverName, String serverType, String lobbyName, String mode, String map) {
    public static final LocationState UNKNOWN = new LocationState("", "", "", "", "");

    private static final String SKYBLOCK = "SKYBLOCK";
    // FALLBACK — verify on live server: island mode reported inside a Kuudra instance.
    private static final String KUUDRA_MODE = "kuudra";

    public LocationState {
        serverName = nullToEmpty(serverName);
        serverType = nullToEmpty(serverType);
        lobbyName = nullToEmpty(lobbyName);
        mode = nullToEmpty(mode);
        map = nullToEmpty(map);
    }

    public boolean isKnown() {
        return !serverName.isEmpty();
    }

    public boolean isSkyBlock() {
        return SKYBLOCK.equalsIgnoreCase(serverType);
    }

    public boolean isKuudra() {
        return isSkyBlock() && mode.toLowerCase(Locale.ROOT).equals(KUUDRA_MODE);
    }

    private static String nullToEmpty(final String value) {
        return value == null ? "" : value;
    }
}
