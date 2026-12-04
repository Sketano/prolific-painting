package com.sketano.prolificpainting.neoforge.compat.flywheel.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.client.BakedLight;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Glow paint on blocks Flywheel builds into meshes (Create contraptions with Flywheel on; Dec 4,
 * Sketano: glow paint on contraptions didn't glow). Glowing quads carry full brightness in their own
 * vertex data, and Flywheel's shaders keep the brighter of that and the contraption's light. But with
 * Sodium installed, Sodium's faster vertex writer for this call (checked in Sodium 0.8.13) writes
 * the light it is given and drops the quad's own, so the glow never reached the mesh.
 *
 * No event covers mesh building. This raises each vertex's light to the quad's baked light before
 * the vertices are written (the rule NeoForge itself applies), so it no longer matters which writer
 * runs. Quads without baked light are untouched. Runs only while a mesh is built, not per frame.
 * Optional: if Flywheel renames this internal class, glow on contraptions just stays off.
 */
@Mixin(targets = "dev.engine_room.flywheel.lib.model.baked.NeoforgeMeshEmitter", remap = false)
public abstract class MeshEmitterMixin {
    @Inject(method = "putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;[FFFFF[IIZ)V",
            at = @At("HEAD"))
    private void prolificpainting$keepBakedLight(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green, float blue,
                                                 float alpha, int[] lightmap, int overlay, boolean readExistingColor, CallbackInfo ci) {
        BakedLight.merge(quad, lightmap);
    }
}
