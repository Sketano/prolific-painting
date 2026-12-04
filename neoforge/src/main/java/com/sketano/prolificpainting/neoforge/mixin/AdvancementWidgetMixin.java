package com.sketano.prolificpainting.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.sketano.prolificpainting.advancement.client.CyclingPaintIcon;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Advancement screen: icons marked to cycle paint colors (First Coat) are drawn in the current
 * color. Wraps only the icon lookup, so other mods changing the screen are unaffected. Client only.
 */
@Mixin(AdvancementWidget.class)
abstract class AdvancementWidgetMixin {
    @ModifyExpressionValue(method = {"draw", "drawHover"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/advancements/DisplayInfo;getIcon()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack prolificpainting$cyclePaint(ItemStack icon) {
        return CyclingPaintIcon.current(icon);
    }
}
