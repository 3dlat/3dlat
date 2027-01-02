package com.kuudrasuite.mixin;

import com.kuudrasuite.feature.look.ModelEffects;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.animal.squid.SquidModel;
import net.minecraft.client.renderer.entity.state.SquidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turns the squid into a single arm for the look of that name. */
@Mixin(SquidModel.class)
abstract class SquidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/SquidRenderState;)V", at = @At("TAIL"))
    private void kuudrasuite$arm(final SquidRenderState state, final CallbackInfo info) {
        ModelEffects.arm(((Model<?>) (Object) this).root(), state);
    }
}
