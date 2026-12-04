package com.sketano.prolificpainting.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.sketano.prolificpainting.advancement.client.CyclingPaintIcon;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** "Advancement made!" toast: same cycling paint icon as the advancement screen. Client only. */
@Mixin(AdvancementToast.class)
abstract class AdvancementToastMixin {
    @ModifyExpressionValue(method = "render", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/advancements/DisplayInfo;getIcon()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack prolificpainting$cyclePaint(ItemStack icon) {
        return CyclingPaintIcon.current(icon);
    }
}
