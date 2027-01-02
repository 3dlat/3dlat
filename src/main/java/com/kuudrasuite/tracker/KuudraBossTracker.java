package com.kuudrasuite.tracker;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;

/**
 * Finds Kuudra (the giant magma cube) in the loaded world and exposes its
 * current health. Read-only: it only inspects entities the client already has.
 */
public final class KuudraBossTracker {
    /** Kuudra is size 30 in real runs; his tentacles go up to 20. */
    private static final int MIN_KUUDRA_SIZE = 24;
    private static final Pattern TIER = Pattern.compile("kuudra's hollow \\(t(\\d)\\)");

    private MagmaCube boss;
    private int tier;

    /**
     * Picks the giant cube with the most health; call once per tick while in a run. Real runs also have a giant
     * cube that stays at 1 health, which is never picked.
     */
    public void tick(final Minecraft client) {
        if (client.level == null) {
            boss = null;
            return;
        }
        boss = null;
        for (final Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof MagmaCube cube && isKuudra(cube) && cube.getHealth() > 1F
                    && (boss == null || cube.getHealth() > boss.getHealth())) {
                boss = cube;
            }
        }
    }

    public static boolean isKuudra(final Entity entity) {
        return entity instanceof MagmaCube cube && cube.getSize() >= MIN_KUUDRA_SIZE;
    }

    public void reset() {
        boss = null;
        tier = 0;
    }

    /** Reads the tier from a sidebar line such as "Kuudra's Hollow (T5)". */
    public void readTier(final String sidebarLine) {
        final Matcher matcher = TIER.matcher(sidebarLine.toLowerCase(Locale.ROOT));
        if (matcher.find()) {
            tier = Integer.parseInt(matcher.group(1));
        }
    }

    /** Changes when another cube is picked. */
    public int id() {
        return boss == null ? -1 : boss.getId();
    }

    public boolean found() {
        return boss != null;
    }

    /** Raw entity health, or -1 when Kuudra is not loaded. */
    public float health() {
        return boss == null ? -1F : boss.getHealth();
    }

    public float maxHealth() {
        return boss == null ? -1F : boss.getMaxHealth();
    }

    public int size() {
        return boss == null ? 0 : boss.getSize();
    }

    /** 1-5, or 0 if the sidebar has not shown it yet. */
    public int tier() {
        return tier;
    }
}
