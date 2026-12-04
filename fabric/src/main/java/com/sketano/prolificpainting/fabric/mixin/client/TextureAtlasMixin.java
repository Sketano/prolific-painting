package com.sketano.prolificpainting.fabric.mixin.client;

import com.sketano.prolificpainting.client.ClientHooks;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A texture atlas was rebuilt: forget sprite lookups made against the old one. NeoForge fires
 * TextureAtlasStitchedEvent at the end of this method; Fabric has no such event.
 */
@Mixin(TextureAtlas.class)
abstract class TextureAtlasMixin {
    @Inject(method = "upload", at = @At("TAIL"))
    private void prolificpainting$stitched(SpriteLoader.Preparations preparations, CallbackInfo ci) {
        ClientHooks.onAtlasStitched((TextureAtlas) (Object) this);
    }
}
