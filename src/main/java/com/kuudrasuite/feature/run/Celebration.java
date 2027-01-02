package com.kuudrasuite.feature.run;

import com.kuudrasuite.ui.Draw;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.phys.Vec3;

/** Fireworks in front of the player that nobody else sees. */
public final class Celebration {
    private static final int ROCKETS = 6;
    private static final int INTERVAL_TICKS = 8;
    private static final double DISTANCE = 12;
    private static final int WHITE = 0xFFFFFF;

    private int left;
    private int wait;
    private int launched;

    public void start() {
        left = ROCKETS;
        wait = 0;
    }

    public void tick(final Minecraft client) {
        if (client.level == null || client.player == null) {
            left = 0;
        }
        if (left == 0 || wait-- > 0) {
            return;
        }
        left--;
        launched++;
        wait = INTERVAL_TICKS;
        // From one side to the other, above whatever the player looks at.
        final Vec3 ahead = Vec3.directionFromRotation(0, client.player.getYRot());
        final double side = (left - (ROCKETS - 1) / 2.0) * 3;
        final Vec3 at = client.player.position().add(ahead.x * DISTANCE - ahead.z * side, 5 + left % 2 * 2,
                ahead.z * DISTANCE + ahead.x * side);
        final FireworkExplosion.Shape shape = left % 2 == 0 ? FireworkExplosion.Shape.STAR
                : FireworkExplosion.Shape.LARGE_BALL;
        client.level.createFireworks(at.x, at.y, at.z, 0, 0, 0, List.of(new FireworkExplosion(shape,
                IntList.of(Draw.theme().main() & WHITE, Draw.theme().deep() & WHITE), IntList.of(WHITE), true, true)));
    }

    /** Rockets since the game started. */
    public int launched() {
        return launched;
    }
}
