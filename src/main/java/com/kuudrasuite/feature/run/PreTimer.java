package com.kuudrasuite.feature.run;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.ui.Chat;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;

/** Notices the user's pre spot, names the time to beat, and compares the first supply with it. */
final class PreTimer {
    /** Everybody stands at their spot when Elle says this, about two seconds into the run. */
    private static final String READY = "[NPC] Elle: Head over to the main platform";
    private static final String TEXT = "kuudrasuite.pre.";

    private final PreTimes times;
    private PreSpot spot;

    PreTimer(final PreTimes times) {
        this.times = times;
    }

    void start() {
        spot = null;
    }

    /** Must see a line after the report has read it. */
    void onChat(final String line, final RunReport report) {
        final Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        if (line.startsWith(READY)) {
            spot = PreSpot.at(client.player.position());
            if (spot != null && !times.all(spot).isEmpty()) {
                show(Component.translatable(TEXT + "target", Chat.strong(spot.label()),
                        Chat.strong(seconds(times.best(spot))), seconds(times.average(spot))));
            }
            return;
        }
        final RunReport.Player user = report.players().get(client.getUser().getName());
        if (spot != null && user != null && !user.supplies.isEmpty()) {
            final PreSpot used = spot;
            // Only the first supply comes from the pre spot. Before showing anything, because that is a chat line too.
            spot = null;
            supplied(client, used, user.supplies.getFirst());
        }
    }

    private void supplied(final Minecraft client, final PreSpot used, final double time) {
        final double average = times.average(used);
        final boolean newBest = time < times.best(used);
        times.add(used, time);
        final MutableComponent text = Component.translatable(TEXT + "time", used.label(), Chat.strong(seconds(time)));
        if (!Double.isNaN(average)) {
            text.append(Component.translatable(TEXT + (time <= average ? "faster" : "slower"),
                    seconds(Math.abs(time - average)))
                    .withStyle(time <= average ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        if (newBest) {
            text.append(Component.translatable(TEXT + "best").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        show(text);
        if (newBest && KuudraConfig.get().phaseAnnouncements) {
            client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.4F));
        }
    }

    private static void show(final Component text) {
        if (KuudraConfig.get().phaseAnnouncements) {
            Chat.show(text);
        }
    }

    private static String seconds(final double seconds) {
        return String.format(Locale.ROOT, "%.1fs", seconds);
    }
}
