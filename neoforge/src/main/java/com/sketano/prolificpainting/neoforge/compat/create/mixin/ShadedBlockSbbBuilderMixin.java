package com.sketano.prolificpainting.neoforge.compat.create.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.client.BakedLight;
import com.sketano.prolificpainting.neoforge.compat.create.ContraptionGlow;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While a contraption buffer is built (see ContraptionGlow), each vertex stores only its quad's baked
 * light: 0 for normal blocks, full brightness for glow paint. That stored light was never used for
 * contraptions before (they're drawn with world light), so nothing else changes. Outside contraption
 * builds this does nothing. Targets the NeoForge builder in Create's bundled library (catnip, via
 * Ponder); optional, client only.
 */
@Mixin(targets = "net.createmod.ponder.render.NeoForgeShadedBlockSbbBuilder", remap = false)
public abstract class ShadedBlockSbbBuilderMixin {
    @Inject(method = "putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;[FFFFF[IIZ)V",
            at = @At("HEAD"))
    private void prolificpainting$storeBakedLight(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green, float blue,
                                                  float alpha, int[] lightmap, int overlay, boolean readExistingColor, CallbackInfo ci) {
        if (!ContraptionGlow.building()) return;
        for (int k = 0; k < lightmap.length && k < 4; k++) lightmap[k] = BakedLight.of(quad, k);
    }
}
