package com.sketano.prolificpainting.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.sketano.prolificpainting.painted.PaintedBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Silk Touch on a painted block drops the painted block item. Fabric has no block-drops event (its
 * loot API changes loot tables, which can't see the paint on one block), so this edits the drop
 * list of the one vanilla method that knows the tool. Same moment NeoForge fires BlockDropsEvent.
 */
@Mixin(Block.class)
abstract class BlockMixin {
    @ModifyExpressionValue(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private static List<ItemStack> prolificpainting$paintDrops(List<ItemStack> drops, BlockState state, Level level, BlockPos pos,
                                                              @Nullable BlockEntity blockEntity, @Nullable Entity entity, ItemStack tool) {
        if (level instanceof ServerLevel server) PaintedBlocks.onDropStacks(server, pos, state, drops, tool);
        return drops;
    }
}
