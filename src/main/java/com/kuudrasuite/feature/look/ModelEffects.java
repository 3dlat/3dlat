package com.kuudrasuite.feature.look;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.SquidRenderState;

/** Changes to a mob's shape and colour, asked for by marks on what is drawn. */
public final class ModelEffects {
    public static final RenderStateDataKey<Integer> TINT = RenderStateDataKey.create(() -> "3dlat tint");
    static final RenderStateDataKey<Boolean> BIG_HEAD = RenderStateDataKey.create(() -> "3dlat big head");
    static final RenderStateDataKey<Boolean> ARM = RenderStateDataKey.create(() -> "3dlat arm");
    static final RenderStateDataKey<Boolean> HEAD_ONLY = RenderStateDataKey.create(() -> "3dlat head only");

    private static final float HEAD_SCALE = 2.2F;
    /** Where the ground is in most models. */
    private static final float FEET = 24;
    private static final int SEGMENTS = 8;
    /** In sixteenths of a block. */
    private static final float SEGMENT_LENGTH = 6;
    /** Where the ground is in a squid's model, which hangs lower than others. */
    private static final float GROUND = 12.8F;
    private static final float PART_LENGTH = 18;

    private ModelEffects() {
    }

    public static void head(final Model<?> model, final Object state) {
        if (!(state instanceof EntityRenderState drawn) || !drawn.getDataOrDefault(BIG_HEAD, false)) {
            return;
        }
        final ModelPart head = model instanceof HeadedModel headed ? headed.getHead()
                : model.root().hasChild("head") ? model.root().getChild("head") : null;
        if (head != null) {
            head.xScale = HEAD_SCALE;
            head.yScale = HEAD_SCALE;
            head.zScale = HEAD_SCALE;
        }
    }

    /** Leaves only the head of a player, on the ground. Players show all their parts again at the next pose. */
    public static void headOnly(final Model<?> model, final Object state) {
        if (!(model instanceof PlayerModel player) || !(state instanceof EntityRenderState drawn)
                || !drawn.getDataOrDefault(HEAD_ONLY, false)) {
            return;
        }
        player.body.visible = false;
        player.leftArm.visible = false;
        player.rightArm.visible = false;
        player.leftLeg.visible = false;
        player.rightLeg.visible = false;
        player.head.y = FEET;
    }

    /** Puts the squid's eight tentacles end to end, thinner towards the tip, as one arm that curls and sways. */
    public static void arm(final ModelPart root, final SquidRenderState state) {
        final boolean arm = state.getDataOrDefault(ARM, false);
        // The model is shared with real squids.
        root.getChild("body").visible = !arm;
        if (!arm) {
            return;
        }
        float y = GROUND;
        float z = 0;
        for (int i = 0; i < SEGMENTS; i++) {
            final ModelPart part = root.getChild("tentacle" + i);
            final float along = (float) i / (SEGMENTS - 1);
            final float sway = (float) Math.sin(state.ageInTicks * 0.08F - i * 0.6F) * 0.15F;
            // Half a turn points up; the tip curls over.
            final float angle = (float) Math.PI - 0.25F + along * along * 2F + sway;
            final float thickness = 4F - 3F * along;
            part.x = 0;
            part.y = y;
            part.z = z;
            part.xRot = angle;
            part.yRot = 0;
            part.zRot = 0;
            part.xScale = thickness;
            part.zScale = thickness;
            part.yScale = SEGMENT_LENGTH * 1.25F / PART_LENGTH;
            y += SEGMENT_LENGTH * (float) Math.cos(angle);
            z += SEGMENT_LENGTH * (float) Math.sin(angle);
        }
    }
}
