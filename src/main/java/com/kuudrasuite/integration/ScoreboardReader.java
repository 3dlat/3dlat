package com.kuudrasuite.integration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** Reads the sidebar as plain text lines, top to bottom. Read-only. */
public final class ScoreboardReader {
    private ScoreboardReader() {
    }

    /** Returns the sidebar title followed by its lines, or an empty list if there is none. */
    public static List<String> readSidebar(final Minecraft client) {
        if (client == null || client.level == null) {
            return List.of();
        }
        final Scoreboard scoreboard = client.level.getScoreboard();
        final Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (objective == null) {
            return List.of();
        }
        final List<PlayerScoreEntry> entries = new ArrayList<>(scoreboard.listPlayerScores(objective));
        entries.removeIf(PlayerScoreEntry::isHidden);
        entries.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());

        final List<String> lines = new ArrayList<>(entries.size() + 1);
        lines.add(ChatParser.strip(objective.getDisplayName().getString()));
        for (final PlayerScoreEntry entry : entries) {
            final PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
            final Component name = PlayerTeam.formatNameForTeam(team, entry.ownerName());
            final String line = ChatParser.strip(name.getString());
            if (!line.isEmpty()) {
                lines.add(line);
            }
        }
        return lines;
    }
}
