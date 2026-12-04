package com.sketano.prolificpainting.fabric.mixin;

import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.tools.held.HeldPaintTool;
import com.sketano.prolificpainting.tools.held.HeldTools;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A paint tool used on a block after the block had its turn (doors open, chests open, everything
 * else gets painted). Fabric's UseBlockCallback runs before the block, and no Fabric event runs
 * between the block and the item, so this hooks the start of the item's own use. Same place
 * NeoForge fires its UseItemOnBlockEvent (ITEM_AFTER_BLOCK), so both loaders behave alike.
 */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void prolificpainting$afterBlock(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (context.getPlayer() == null) return;
        ItemStack self = (ItemStack) (Object) this;
        // Client: the click got past the block to a held tool, so hold-to-paint may start.
        if (context.getLevel().isClientSide() && self.getItem() instanceof HeldPaintTool) HeldTools.clientClickPassed.run();
        InteractionResult result = PaintInteractions.afterBlock(context.getPlayer(), context.getLevel(), context.getClickedPos(),
                context.getClickedFace(), context.getHand(), self);
        if (result != null) cir.setReturnValue(InteractionResult.sidedSuccess(context.getLevel().isClientSide()));
    }
}
