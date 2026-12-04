package com.sketano.prolificpainting.fabric.mixin.client;

import com.sketano.prolificpainting.client.ClientFallingPaint;
import com.sketano.prolificpainting.fabric.client.PaintableFabricModel;
import com.sketano.prolificpainting.painting.PaintEntry;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.FallingBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a falling block with the paint it carries (sand, gravel... see PaintCarry). Fabric's version
 * of the NeoForge Mixin: vanilla passes no extra model data on Fabric, so this swaps the model for a
 * copy that always draws painted. Optional (require = 0): if another mod changes this renderer,
 * falling blocks just look unpainted while they fall.
 */
@Mixin(FallingBlockRenderer.class)
abstract class FallingBlockRendererMixin {
    /** Painted copies per (model, paint), so drawing a falling block makes no new objects each frame. Render thread only. */
    @Unique
    private static final Map<Object, BakedModel> prolificpainting$copies = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Object, BakedModel> eldest) {
            return size() > 64;
        }
    };

    /** The paint of the entity being drawn. Render thread only. */
    @Unique
    private static PaintEntry prolificpainting$paint;

    @Inject(method = "render(Lnet/minecraft/world/entity/item/FallingBlockEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), require = 0)
    private void prolificpainting$start(FallingBlockEntity entity, float yaw, float partialTick, com.mojang.blaze3d.vertex.PoseStack pose,
                                       net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
        prolificpainting$paint = ClientFallingPaint.get(entity);
    }

    @ModifyArg(method = "render(Lnet/minecraft/world/entity/item/FallingBlockEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JI)V"),
            index = 1, require = 0)
    private BakedModel prolificpainting$paintModel(BakedModel model) {
        PaintEntry paint = prolificpainting$paint;
        if (paint == null) return model;
        return prolificpainting$copies.computeIfAbsent(java.util.List.of(model, paint), k -> PaintableFabricModel.withPaint(model, paint));
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/item/FallingBlockEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"), require = 0)
    private void prolificpainting$end(FallingBlockEntity entity, float yaw, float partialTick, com.mojang.blaze3d.vertex.PoseStack pose,
                                     net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
        prolificpainting$paint = null;
    }
}
