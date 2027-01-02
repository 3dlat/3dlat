package com.kuudrasuite.tracker;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.ui.Chat;
import com.kuudrasuite.util.DebugLog;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Spots Rend pulls in Kuudra's final phase: a burst of health loss over
 * consecutive ticks that is far larger than normal damage. Shows each pull
 * in the player's own chat only; nothing is sent to the server.
 *
 * The T5 scale and the smallest pull were checked against the pulls IQ reports in real runs.
 */
public final class RendTracker {
    /** A tick counts towards a burst if Kuudra lost at least this share of max health in it. */
    private static final float BURST_TICK_MIN_FRACTION = 0.003F;
    /** Smaller bursts are normal damage. In T5 this is 16M, the smallest pull IQ reports. */
    private static final float PULL_MIN_FRACTION = 1F / 15F;
    /** Damage per point of entity health in the T5 final phase. */
    private static final double T5_DAMAGE_PER_HEALTH = 9_600.0;
    private static final String VICTORY = "KUUDRA DOWN!";
    private static final String KILL = "the kill";

    private final DebugLog debugLog;

    private float lastHealth = -1F;
    private float fullHealth;
    private int tier;
    private int bossId = -1;
    private float burstLost;
    private int burstTicks;
    private long burstStartMillis;

    public RendTracker(final DebugLog debugLog) {
        this.debugLog = debugLog;
    }

    public void onPhaseChange(final KuudraPhase previous, final KuudraPhase next) {
        lastHealth = -1F;
        bossId = -1;
        resetBurst();
    }

    public void tick(final Minecraft client, final KuudraPhase phase, final long phaseElapsedMillis,
                     final KuudraBossTracker boss) {
        final KuudraConfig config = KuudraConfig.get();
        // The last health is kept when Kuudra is gone: the killing hit took all of it.
        if (phase != KuudraPhase.FINAL || !boss.found()) {
            return;
        }
        final float health = boss.health();
        if (boss.id() != bossId) {
            bossId = boss.id();
            lastHealth = -1F;
            fullHealth = 0F;
            resetBurst();
        }
        // The game caps the maximum it reports, so the health itself can be higher.
        fullHealth = Math.max(fullHealth, Math.max(boss.maxHealth(), health));
        final float max = fullHealth;
        tier = boss.tier();
        if (health < 0F || max <= 0F) {
            return;
        }
        if (config.kuudraDataLogging && health != lastHealth) {
            debugLog.write("kuudra_hp", String.format(Locale.ROOT, "t=%dms hp=%.1f max=%.1f size=%d tier=%d",
                    phaseElapsedMillis, health, max, boss.size(), boss.tier()));
        }
        if (lastHealth >= 0F) {
            final float drop = lastHealth - health;
            if (drop >= max * BURST_TICK_MIN_FRACTION) {
                if (burstTicks == 0) {
                    burstStartMillis = phaseElapsedMillis;
                }
                burstLost += drop;
                burstTicks++;
            } else if (burstTicks > 0) {
                finishBurst(client);
            }
        }
        lastHealth = health;
    }

    /** Must see the victory line before the phase changes, which forgets the health. */
    public void onChat(final String line) {
        if (lastHealth < 0F || !line.equals(VICTORY)) {
            return;
        }
        final Minecraft client = Minecraft.getInstance();
        finishBurst(client);
        report(client, lastHealth, KILL);
        lastHealth = -1F;
    }

    private void finishBurst(final Minecraft client) {
        report(client, burstLost, "at=" + burstStartMillis + "ms");
        resetBurst();
    }

    private void report(final Minecraft client, final float lost, final String when) {
        if (lost < fullHealth * PULL_MIN_FRACTION) {
            return;
        }
        debugLog.write("rend", String.format(Locale.ROOT, "pull hpLost=%.1f %s tier=%d", lost, when, tier));
        final KuudraConfig config = KuudraConfig.get();
        if (config.rendTracker && (!config.rendTuxedoOnly || wearingTuxedo(client))) {
            Chat.show(Component.translatable("kuudrasuite.rend.pull",
                    // The killing pull may have done more than the health that was left.
                    Chat.strong(formatDamage(lost) + (when.equals(KILL) ? "+" : ""))));
        }
    }

    private String formatDamage(final float lost) {
        if (tier == 5) {
            return String.format(Locale.ROOT, "%.2fM", lost * T5_DAMAGE_PER_HEALTH / 1_000_000.0);
        }
        return String.format(Locale.ROOT, "%.1f%% HP", lost / fullHealth * 100.0);
    }

    private static boolean wearingTuxedo(final Minecraft client) {
        return client.player != null && client.player.getItemBySlot(EquipmentSlot.CHEST)
                .getHoverName().getString().contains("Tuxedo");
    }

    private void resetBurst() {
        burstLost = 0F;
        burstTicks = 0;
        burstStartMillis = 0L;
    }
}
