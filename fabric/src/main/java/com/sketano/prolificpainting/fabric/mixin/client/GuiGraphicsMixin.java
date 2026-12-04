package com.sketano.prolificpainting.fabric.mixin.client;

import com.sketano.prolificpainting.client.ClientHooks;
import com.sketano.prolificpainting.client.PaintMeter;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The paint meter on tools in slots. NeoForge has item decorators for this; Fabric has no hook for
 * drawing on an item slot, so this runs at the end of vanilla's slot decorations (count, wear bar,
 * cooldown), the same moment NeoForge draws its decorators. Other items return after one set lookup.
 */
@Mixin(GuiGraphics.class)
abstract class GuiGraphicsMixin {
    /** Items that show the meter. Filled on first use (items are registered by then). Render thread only. */
    @Unique
    private static Set<Item> prolificpainting$meterItems;

    @Inject(method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V", at = @At("TAIL"))
    private void prolificpainting$paintMeter(Font font, ItemStack stack, int x, int y, @Nullable String text, CallbackInfo ci) {
        if (stack.isEmpty()) return;
        if (prolificpainting$meterItems == null) prolificpainting$meterItems = Set.copyOf(ClientHooks.paintMeterItems());
        if (prolificpainting$meterItems.contains(stack.getItem())) PaintMeter.render((GuiGraphics) (Object) this, stack, x, y);
    }
}
