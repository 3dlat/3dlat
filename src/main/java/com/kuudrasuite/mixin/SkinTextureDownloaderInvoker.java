package com.kuudrasuite.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The game's own preparation of a downloaded skin. */
@Mixin(SkinTextureDownloader.class)
public interface SkinTextureDownloaderInvoker {
    @Invoker("processLegacySkin")
    static NativeImage kuudrasuite$process(final NativeImage image, final String name) {
        throw new AssertionError();
    }
}
