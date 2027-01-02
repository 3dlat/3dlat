package com.kuudrasuite.util;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

/** The real players nearby, which inside a run are the team. */
public final class Team {
    /** Real accounts; the players that Hypixel uses for NPCs have another kind of id. */
    private static final int ACCOUNT_UUID_VERSION = 4;

    private Team() {
    }

    /** Includes the user. */
    public static List<AbstractClientPlayer> players() {
        final Minecraft client = Minecraft.getInstance();
        return client.level == null ? List.of() : client.level.players().stream()
                .filter(player -> player == client.player || player.getUUID().version() == ACCOUNT_UUID_VERSION)
                .toList();
    }
}
