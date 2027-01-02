package com.kuudrasuite.tracker;

import com.kuudrasuite.util.DebugLog;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;

/** Logs every kind of mob once per run, which shows what Hypixel builds Kuudra and his tentacles from. */
public final class EntitySurvey {
    private final DebugLog debugLog;
    private final Set<String> seen = new HashSet<>();

    public EntitySurvey(final DebugLog debugLog) {
        this.debugLog = debugLog;
    }

    public void onPhaseChange(final KuudraPhase previous, final KuudraPhase next) {
        if (next == KuudraPhase.SUPPLIES) {
            seen.clear();
        }
    }

    public void tick(final Minecraft client, final KuudraPhase phase) {
        for (final Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof Mob mob) {
                final String kind = EntityType.getKey(mob.getType()).getPath()
                        + (mob instanceof MagmaCube cube ? " size=" + cube.getSize() : "")
                        + (mob.isInvisible() ? " invisible" : "");
                if (seen.add(kind)) {
                    debugLog.write("mob", kind + " in " + phase + " at " + mob.blockPosition().toShortString());
                }
            }
        }
    }
}
