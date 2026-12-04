package com.sketano.prolificpainting.fabric.mixin;

import com.sketano.prolificpainting.painted.PaintedBlocks;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Painted block items place painted blocks. Fabric has no "block placed" event. Runs once the block
 * is in the world (and the other half of beds and doors too), just before the item is used up, so
 * the paint can still be read off the stack. Claim mods refuse placement earlier, through
 * UseBlockCallback, so reaching this point means the block really was placed.
 */
@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;consume(ILnet/minecraft/world/entity/LivingEntity;)V"))
    private void prolificpainting$onPlaced(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (context.getPlayer() == null || !(context.getLevel() instanceof ServerLevel level)) return;
        // One position is enough: painting one half of a bed or door paints the other (MultiBlockParts).
        PaintedBlocks.onPlaced(context.getPlayer(), level, List.of(context.getClickedPos()), level.getBlockState(context.getClickedPos()));
    }
}
