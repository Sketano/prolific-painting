package com.sketano.prolificpainting.neoforge.compat.sable.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sable draws a one-block sub-level through its own shortcut: it hands the model the world's stored
 * model data for that spot, skipping the model's own {@code getModelData} step (Dec 1, Sketano: 1-block
 * sub-levels showed unpainted; bigger ones go through Sable's normal section path and were fine). That
 * skipped step is where our painted models add the paint, so this runs it, around Sable's call, the way
 * vanilla chunk building does. Any other mod's model that adds its own data benefits too. Optional:
 * only applied with Sable installed; if Sable renames this, single blocks just look plain again.
 */
@Mixin(targets = "dev.ryanhcode.sable.neoforge.platform.SableSubLevelRenderPlatformImpl", remap = false)
public abstract class SableSingleBlockRenderMixin {
    @WrapOperation(method = "tesselateBlock",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateWithoutAO(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JILnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V"))
    private void prolificpainting$modelData(ModelBlockRenderer renderer, BlockAndTintGetter level, BakedModel model, BlockState state, BlockPos pos,
            PoseStack pose, VertexConsumer consumer, boolean checkSides, RandomSource random, long seed, int overlay,
            ModelData data, RenderType renderType, Operation<Void> original) {
        // The sub-level's blocks live in the client world (in Sable's plot area), so the world answers for the paint.
        var world = Minecraft.getInstance().level;
        ModelData full = world == null ? data : model.getModelData(world, pos, state, data);
        original.call(renderer, level, model, state, pos, pose, consumer, checkSides, random, seed, overlay, full, renderType);
    }
}
