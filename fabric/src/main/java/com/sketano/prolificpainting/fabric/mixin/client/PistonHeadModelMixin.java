package com.sketano.prolificpainting.fabric.mixin.client;

import com.sketano.prolificpainting.client.ClientMovingPaint;
import com.sketano.prolificpainting.fabric.client.PaintableFabricModel;
import net.minecraft.client.renderer.blockentity.PistonHeadRenderer;
import net.minecraft.client.resources.model.BakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Draws blocks a piston is moving with their paint (see ClientMovingPaint). Fabric has no event
 * here, so this swaps the model for a painted copy, like FallingBlockRendererMixin. With no paint it
 * swaps in the plain model: vanilla draws the block at the spot it left, and the normal model would
 * take the paint of whatever block is there now. Optional (require = 0): if another mod changes this
 * renderer, blocks just look unpainted while they move.
 */
@Mixin(PistonHeadRenderer.class)
abstract class PistonHeadModelMixin {
    @ModifyArg(method = "renderBlock",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JI)V"),
            index = 1, require = 0)
    private BakedModel prolificpainting$paintModel(BakedModel model) {
        return PaintableFabricModel.withPaint(model, ClientMovingPaint.drawing());
    }
}
