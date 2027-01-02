package com.kuudrasuite.feature.stun;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.util.DebugLog;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;

/**
 * Tells the stunner when to throw the pearl for the skip: while the team still shoots the stunned Kuudra, so that
 * it lands as he goes down. That takes about the same time after a pod breaks in every run. It only reminds:
 * the player throws. A pearl thrown before or during the reminder ends it.
 */
public final class PearlReminder {
    private static final String POD = " destroyed one of Kuudra's pods!";
    private static final int SHOW_TICKS = 30;
    private static final int TICKS_PER_SECOND = 20;
    /** A pearl without a known thrower is the player's when it appears this close. */
    private static final double OWN_RANGE = 3;

    private final DebugLog debugLog;
    /** Ticks since the player broke the pod, or -1 without that. */
    private int elapsed = -1;
    private boolean stun;
    private boolean thrown;
    private int pearlId;
    private int reminders;

    public PearlReminder(final DebugLog debugLog) {
        this.debugLog = debugLog;
    }

    public void register() {
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (elapsed >= 0 && entity instanceof ThrownEnderpearl pearl && isOwn(pearl)) {
                onThrow(pearl);
            }
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (thrown && entity.getId() == pearlId) {
                pearlId = 0;
                log("landed");
            }
        });
    }

    public void onPhaseChange(final KuudraPhase previous, final KuudraPhase next) {
        stun = next == KuudraPhase.STUN_DPS;
        if (next != KuudraPhase.FINAL) {
            elapsed = -1;
            thrown = false;
        }
    }

    public void onChat(final String line) {
        final Player player = Minecraft.getInstance().player;
        // Only the stunner skips with a pearl; the others are shooting.
        if (stun && elapsed < 0 && player != null && line.equals(player.getScoreboardName() + POD)) {
            elapsed = 0;
        }
    }

    public void tick(final Minecraft client) {
        if (elapsed < 0) {
            return;
        }
        final KuudraConfig config = KuudraConfig.get();
        if (config.pearlReminder && stun && !thrown
                && elapsed == Math.round(config.pearlAfterPodSeconds * TICKS_PER_SECOND)) {
            reminders++;
            client.gui.hud.setTimes(0, SHOW_TICKS, 5);
            client.gui.hud.setTitle(Component.translatable("kuudrasuite.pearl.now").withStyle(ChatFormatting.AQUA));
            client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F));
        }
        elapsed++;
    }

    private void onThrow(final ThrownEnderpearl pearl) {
        final KuudraConfig config = KuudraConfig.get();
        final int sinceReminder = elapsed - Math.round(config.pearlAfterPodSeconds * TICKS_PER_SECOND);
        if (config.pearlReminder && !thrown && sinceReminder >= 0 && sinceReminder <= SHOW_TICKS) {
            Minecraft.getInstance().gui.hud.clearTitles();
        }
        thrown = true;
        pearlId = pearl.getId();
        log("thrown");
    }

    /** Real throws and landings, next to the phase lines, show which delay fits. */
    private void log(final String what) {
        debugLog.write("pearl", String.format(Locale.ROOT, "%s %.2fs after the pod broke", what,
                elapsed / (double) TICKS_PER_SECOND));
    }

    private static boolean isOwn(final ThrownEnderpearl pearl) {
        final Entity player = Minecraft.getInstance().player;
        final Entity owner = pearl.getOwner();
        return player != null && (owner == player
                || owner == null && pearl.position().distanceTo(player.getEyePosition()) < OWN_RANGE);
    }

    /** How often the reminder has been shown. */
    public int reminders() {
        return reminders;
    }
}
