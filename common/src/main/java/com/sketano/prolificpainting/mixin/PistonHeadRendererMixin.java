package com.sketano.prolificpainting.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.client.ClientMovingPaint;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.PistonHeadRenderer;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Notes which moving block is being drawn, so each loader's own Mixin can paint its model. Neither
 * loader has an event here: vanilla draws moving blocks itself, without asking the model for its
 * paint. Optional (require = 0): if another mod changes this renderer, blocks just look unpainted
 * while a piston moves them.
 */
@Mixin(PistonHeadRenderer.class)
abstract class PistonHeadRendererMixin {
    @Inject(method = "render(Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("HEAD"), require = 0)
    private void prolificpainting$start(PistonMovingBlockEntity block, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        ClientMovingPaint.startDrawing(block);
    }

    @Inject(method = "render(Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("RETURN"), require = 0)
    private void prolificpainting$end(PistonMovingBlockEntity block, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        ClientMovingPaint.stopDrawing();
    }
}
