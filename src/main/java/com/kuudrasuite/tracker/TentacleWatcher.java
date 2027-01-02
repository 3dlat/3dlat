package com.kuudrasuite.tracker;

import com.kuudrasuite.util.DebugLog;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.phys.Vec3;

/** Tells whether the player stands where one of Kuudra's tentacles can grab them. */
public final class TentacleWatcher {
    /** The magma cubes a tentacle is stacked from. IQ tells them by the same sizes and health. */
    private static final Set<Integer> SIZES = Set.of(13, 16, 20);
    /** Kuudra has more, a tentacle in a logged run had 400. */
    private static final float MAX_HEALTH = 10_000F;
    /** The chat line comes a moment after the grab, and may find the player already moved by it. */
    private static final int LOOK_BACK_TICKS = 5;
    /** Several lines in this time are one attack. */
    private static final int SAME_ATTACK_TICKS = 20;
    private static final double SURVEY_BLOCKS = 45;
    private static final String HIT = "Kuudra's Tentacle hit you";

    /** One tick: the distance to every tentacle in sight, by entity id. */
    private record Moment(Vec3 player, Map<Integer, Double> distances) {
        private double nearest() {
            return distances.values().stream().mapToDouble(Double::doubleValue).min().orElse(Double.NaN);
        }
    }

    private final DebugLog debugLog;
    private final GrabReach reach;
    private final Deque<Moment> recent = new ArrayDeque<>();
    private long tick;
    private long lastHit = -SAME_ATTACK_TICKS;

    public TentacleWatcher(final DebugLog debugLog, final GrabReach reach) {
        this.reach = reach;
        this.debugLog = debugLog;
    }

    public static boolean isTentacle(final Entity entity) {
        return entity instanceof MagmaCube cube && SIZES.contains(cube.getSize())
                && cube.isAlive() && cube.getMaxHealth() < MAX_HEALTH;
    }

    public void tick(final Minecraft client, final boolean inRun) {
        tick++;
        if (!inRun || client.level == null || client.player == null) {
            recent.clear();
            return;
        }
        recent.addLast(new Moment(client.player.position(), distances(client)));
        if (recent.size() > LOOK_BACK_TICKS) {
            recent.removeFirst();
        }
    }

    private static Map<Integer, Double> distances(final Minecraft client) {
        final Map<Integer, Double> distances = new HashMap<>();
        for (final Entity entity : client.level.entitiesForRendering()) {
            if (isTentacle(entity)) {
                distances.put(entity.getId(), Math.hypot(entity.getX() - client.player.getX(),
                        entity.getZ() - client.player.getZ()));
            }
        }
        return distances;
    }

    public void onChat(final String line) {
        // The line can also arrive after the run, in another place.
        if (!line.startsWith(HIT) || recent.isEmpty() || Minecraft.getInstance().level == null
                || tick - lastHit < SAME_ATTACK_TICKS) {
            return;
        }
        lastHit = tick;
        // The tentacle that is nearest now, at its farthest in the last moments: before it moved the player.
        final Map<Integer, Double> now = recent.getLast().distances;
        final Integer attacker = now.keySet().stream().min(Comparator.comparing(now::get)).orElse(null);
        Moment from = recent.getFirst();
        double distance = Double.NaN;
        for (final Moment moment : recent) {
            final double at = moment.distances.getOrDefault(attacker, Double.NaN);
            if (at > distance || Double.isNaN(distance) && !Double.isNaN(at)) {
                from = moment;
                distance = at;
            }
        }
        reach.add(distance, from.player.x, from.player.y, from.player.z);
        debugLog.write("tentacle", String.format(Locale.ROOT, "hit from %.1f at %.1f %.1f %.1f, measured=%d reach=%.1f",
                distance, from.player.x, from.player.y, from.player.z, reach.measuredHits(), reach.blocks()));
        // Shows which cube really reaches the player, since the nearest known tentacle often is too far away.
        final Minecraft client = Minecraft.getInstance();
        final StringBuilder cubes = new StringBuilder("cubes size:x,y,z from the player");
        for (final Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof MagmaCube cube && entity.position().distanceTo(from.player) < SURVEY_BLOCKS) {
                final Vec3 offset = entity.position().subtract(from.player);
                cubes.append(String.format(Locale.ROOT, " %d:%.0f,%.0f,%.0f", cube.getSize(), offset.x, offset.y, offset.z));
            }
        }
        debugLog.write("tentacle", cubes.toString());
    }

    /** Whether a tentacle can grab the player here: one is close enough, or in sight where one has hit before. */
    public boolean danger() {
        if (recent.isEmpty()) {
            return false;
        }
        final Moment now = recent.getLast();
        return !now.distances.isEmpty() && (now.nearest() <= reach.blocks()
                || reach.wasHitAt(now.player.x, now.player.y, now.player.z));
    }

    /** Whether this tentacle is close enough to grab the player; null when it is none, or outside a run. */
    public Boolean reaches(final Entity entity) {
        if (recent.isEmpty() || !isTentacle(entity)) {
            return null;
        }
        final Double distance = recent.getLast().distances.get(entity.getId());
        return distance == null ? null : distance <= reach.blocks();
    }

    public GrabReach reach() {
        return reach;
    }
}
