package com.kuudrasuite.feature.lastbreath;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.ui.Chat;
import com.kuudrasuite.ui.hud.LastBreathCard;
import com.kuudrasuite.util.DebugLog;
import com.kuudrasuite.util.Team;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Shows which players shoot the Last Breath bow in Kuudra, from the arrows and held items the game already
 * sees. Optionally tells the party once per run; that is off by default and blocked by Safe Mode.
 */
public final class LastBreathTracker {
    private static final String ITEM_NAME = "Last Breath";
    private static final String ITEM_ID = "LAST_BREATH";
    /** Players may swap weapons before their arrow shows up. */
    private static final int HELD_TICKS = 10;
    /** An arrow without a known shooter counts for the nearest player within this distance of it. */
    private static final double SHOOTER_RANGE = 4;

    private final DebugLog debugLog;
    private final Consumer<String> shotListener;
    private final ShotLog log = new ShotLog();
    private final LastBreathCard card = new LastBreathCard(this::cardShots);
    private final RunShots run = new RunShots();
    private final PartyMessage party = new PartyMessage();
    private final Map<UUID, Long> lastHeld = new HashMap<>();
    private final List<AbstractArrow> newArrows = new ArrayList<>();
    private ClientLevel level;
    private long tick;
    private int alerts;
    private boolean active;

    /** The listener gets the player of every new shot in a run. */
    public LastBreathTracker(final DebugLog debugLog, final Consumer<String> shotListener) {
        this.shotListener = shotListener;
        this.debugLog = debugLog;
    }

    public void register() {
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof AbstractArrow arrow) {
                newArrows.add(arrow);
            }
        });
    }

    public void onPhaseChange(final KuudraPhase previous, final KuudraPhase next) {
        run.phase(next, tick);
        if (next == KuudraPhase.SUPPLIES || next == KuudraPhase.NONE) {
            log.newRun();
        }
    }

    public void onChat(final String line) {
        party.message(line, tick);
    }

    /** Call every tick, also outside Kuudra, so that nothing is kept from other places. */
    public void tick(final Minecraft client, final boolean inKuudra) {
        tick++;
        final KuudraConfig config = KuudraConfig.get();
        if (client.level != level) {
            level = client.level;
            clear();
        }
        active = level != null && client.player != null && inKuudra && config.lastBreathTracker;
        if (!active) {
            clear();
            return;
        }
        for (final Player player : level.players()) {
            if (isLastBreath(player.getMainHandItem())) {
                lastHeld.put(player.getUUID(), tick);
            }
        }
        newArrows.forEach(this::count);
        newArrows.clear();
        report(client, config);
    }

    private void count(final AbstractArrow arrow) {
        final Player shooter = arrow.level() == level ? shooter(arrow) : null;
        if (shooter == null || tick - lastHeld.getOrDefault(shooter.getUUID(), -1L - HELD_TICKS) > HELD_TICKS) {
            return;
        }
        final String name = shooter.getScoreboardName();
        if (run.shot(name, tick)) {
            shotListener.accept(name);
        }
        if (log.add(name, tick)) {
            Chat.show(Component.translatable("kuudrasuite.last_breath.used", Chat.strong(name)));
            if (shooter != Minecraft.getInstance().player) {
                showShooter(name);
            }
        }
    }

    /** Smaller than a title, so that it does not cover the supplies. */
    private static void showShooter(final String name) {
        final Minecraft client = Minecraft.getInstance();
        client.gui.hud.setTimes(0, 25, 5);
        client.gui.hud.setSubtitle(Component.translatable("kuudrasuite.last_breath.used", Chat.strong(name))
                .withStyle(ChatFormatting.GOLD));
        client.gui.hud.setTitle(Component.empty());
        client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1F));
    }

    private void report(final Minecraft client, final KuudraConfig config) {
        final RunShots.Event event = run.tick(tick);
        if (event != RunShots.Event.NONE) {
            debugLog.write("last_breath", event + " " + run.summary());
        }
        if (!config.lastBreathPartyMessage || !config.chatFeaturesAllowed()) {
            party.clear();
        } else if (event != RunShots.Event.NONE) {
            party.set(event == RunShots.Event.MISSING ? "No Last Breath!" : "Last Breath: " + run.summary(), tick);
        }
        final String partyText = party.due(tick);
        if (partyText != null) {
            client.getConnection().sendCommand("pc " + partyText);
        }
        if (event == RunShots.Event.MISSING) {
            alerts++;
            client.gui.hud.clearTitles();
            client.gui.hud.setTimes(0, 20, 5);
            client.gui.hud.setTitle(Component.translatable("kuudrasuite.last_breath.missing")
                    .withStyle(ChatFormatting.RED));
            client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 2F));
        }
    }

    /** Leaves the run alone: the world object can be replaced in the middle of one, and phases end it. */
    private void clear() {
        log.clear();
        party.clear();
        lastHeld.clear();
        newArrows.clear();
    }

    private Player shooter(final AbstractArrow arrow) {
        final Entity owner = arrow.getOwner();
        if (owner != null) {
            return owner instanceof Player player ? player : null;
        }
        Player nearest = null;
        double best = SHOOTER_RANGE * SHOOTER_RANGE;
        for (final Player player : level.players()) {
            final double distance = player.getEyePosition().distanceToSqr(arrow.position());
            if (distance < best) {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    private static boolean isLastBreath(final ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && ITEM_ID.equals(data.copyTag().getStringOr("id", ""))
                || stack.getHoverName().getString().contains(ITEM_NAME);
    }

    /** How often the missing Last Breath alert has been shown. */
    public int alerts() {
        return alerts;
    }

    /** Shots per player in this run. */
    public Map<String, Integer> shots() {
        return log.totals();
    }

    /** The whole team, also those without a shot; null outside Kuudra. */
    private Map<String, Integer> cardShots() {
        if (!active) {
            return null;
        }
        final Map<String, Integer> shots = shots();
        Team.players().forEach(player -> shots.putIfAbsent(player.getScoreboardName(), 0));
        return shots;
    }

    public LastBreathCard card() {
        return card;
    }
}
