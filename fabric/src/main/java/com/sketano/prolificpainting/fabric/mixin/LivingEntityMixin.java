package com.sketano.prolificpainting.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.sketano.prolificpainting.splotch.InvisibilityReveal;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Mobs see painted invisible mobs and players (InvisibilityReveal). NeoForge fires
 * LivingVisibilityEvent at the end of getVisibilityPercent; Fabric API (0.116.18) has no such hook,
 * so this multiplies the returned value at the same spot. MixinExtras, so other mods changing the
 * same value still stack.
 */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @ModifyReturnValue(method = "getVisibilityPercent", at = @At("RETURN"))
    private double prolificpainting$paintRevealsInvisible(double visibility) {
        return visibility * InvisibilityReveal.multiplier((LivingEntity) (Object) this);
    }
}
