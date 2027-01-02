package com.kuudrasuite.mixin;

import com.kuudrasuite.KuudraSuiteClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hears that one of the user's arrows has hit; the sound itself still plays. */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    @Inject(method = "handleSoundEvent", at = @At("TAIL"))
    private void kuudrasuite$arrowHit(final ClientboundSoundPacket packet, final CallbackInfo info) {
        if (packet.getSound().value().location().equals(SoundEvents.ARROW_HIT_PLAYER.location())) {
            KuudraSuiteClient.weaponRunes().onArrowHit();
        }
    }
}
