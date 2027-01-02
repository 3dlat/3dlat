package com.kuudrasuite.mixin;

import com.kuudrasuite.KuudraSuiteClient;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets the chosen looks replace what is drawn for an entity. */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @ModifyReturnValue(method = "extractEntity", at = @At("RETURN"))
    private EntityRenderState kuudrasuite$changeLook(final EntityRenderState state, final Entity entity,
                                                     final float partialTick) {
        return KuudraSuiteClient.changeLook(state, entity, partialTick);
    }
}
