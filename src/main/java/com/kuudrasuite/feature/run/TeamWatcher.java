package com.kuudrasuite.feature.run;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.ui.hud.TeamCard;
import com.kuudrasuite.util.Team;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Shows what is known about the teammates once per team, when they are there. */
public final class TeamWatcher {
    /** Teammates load in a moment after the player. */
    private static final int WAIT_TICKS = 60;

    private final TeamCard card;
    private List<String> shown = List.of();
    private int wait;

    public TeamWatcher(final PlayerHistory history, final PlayerNotes notes) {
        card = new TeamCard(history, notes);
    }

    public TeamCard card() {
        return card;
    }

    public void onPhaseChange(final KuudraPhase previous, final KuudraPhase next) {
        wait = next == KuudraPhase.WAITING || next == KuudraPhase.SUPPLIES ? WAIT_TICKS : 0;
    }

    public void tick(final Minecraft client) {
        if (wait == 0 || --wait > 0 || client.level == null || !KuudraConfig.get().teamCard) {
            return;
        }
        final List<String> team = Team.players().stream().filter(player -> player != client.player)
                .map(Player::getScoreboardName).filter(name -> name.matches(RunReport.NAME)).sorted().toList();
        if (!team.isEmpty() && !team.equals(shown)) {
            shown = team;
            card.show(team);
        }
    }
}
