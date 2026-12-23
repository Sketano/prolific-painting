package com.sketano.prolificpainting.neoforge.mixin;

import com.sketano.prolificpainting.client.ClientMovingPaint;
import com.sketano.prolificpainting.neoforge.client.PaintableBlockModel;
import com.sketano.prolificpainting.painting.PaintEntry;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Draws blocks a piston is moving with their paint (see ClientMovingPaint). NeoForge draws them in
 * its own method, with empty model data and no event; this only swaps that one argument for model
 * data holding the paint, like FallingBlockRendererMixin. Optional (require = 0): if a NeoForge
 * update changes the method, blocks just look unpainted while they move.
 */
@Mixin(ClientHooks.class)
abstract class MovingBlockModelMixin {
    @ModifyArg(method = "renderPistonMovedBlocks",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JILnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V"),
            index = 10, require = 0)
    private static ModelData prolificpainting$paintModel(ModelData data) {
        PaintEntry paint = ClientMovingPaint.drawing();
        return paint == null ? data : data.derive().with(PaintableBlockModel.PAINT, paint).build();
    }
}
