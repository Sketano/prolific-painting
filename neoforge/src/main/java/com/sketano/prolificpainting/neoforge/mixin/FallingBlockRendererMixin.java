package com.sketano.prolificpainting.neoforge.mixin;

import com.sketano.prolificpainting.client.ClientFallingPaint;
import com.sketano.prolificpainting.neoforge.client.PaintableBlockModel;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.FallingBlockRenderer;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a falling block with the paint it carries (sand, gravel... see PaintCarry). Vanilla draws it
 * with empty model data; this only swaps that one argument for model data holding the paint, which
 * our wrapped block models already understand. Optional (require = 0): if another mod changes this
 * renderer, falling blocks just look unpainted while they fall.
 * NeoForge only: it passes the paint through NeoForge's model data. Fabric needs its own version.
 */
@Mixin(FallingBlockRenderer.class)
public abstract class FallingBlockRendererMixin {
    /** The entity being drawn. Render thread only. */
    @Unique
    private static PaintEntry prolificpainting$paint;

    @Inject(method = "render(Lnet/minecraft/world/entity/item/FallingBlockEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), require = 0)
    private void prolificpainting$start(FallingBlockEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        prolificpainting$paint = ClientFallingPaint.get(entity);
    }

    @ModifyArg(method = "render(Lnet/minecraft/world/entity/item/FallingBlockEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JILnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V"),
            index = 10, require = 0)
    private ModelData prolificpainting$paintModel(ModelData data) {
        PaintEntry paint = prolificpainting$paint;
        return paint == null ? data : data.derive().with(PaintableBlockModel.PAINT, paint).build();
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/item/FallingBlockEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"), require = 0)
    private void prolificpainting$end(FallingBlockEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        prolificpainting$paint = null;
    }
}
