package com.kuudrasuite.mixin;

import com.kuudrasuite.feature.look.ModelEffects;
import net.minecraft.client.model.Model;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every model starts its pose here, so what is changed lasts for exactly one mob. */
@Mixin(Model.class)
abstract class ModelMixin {
    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void kuudrasuite$bigHead(final Object state, final CallbackInfo info) {
        ModelEffects.head((Model<?>) (Object) this, state);
        ModelEffects.headOnly((Model<?>) (Object) this, state);
    }
}
