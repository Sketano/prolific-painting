package com.sketano.prolificpainting.fabric.mixin.client;

import com.sketano.prolificpainting.client.ToolPoses;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third-person arm poses while working a tool (roller held out, spray can and paint gun aimed).
 * NeoForge lets mods add arm poses; Fabric can't, so this poses the arms right after vanilla has
 * (the start of the swing animation, which vanilla runs next), about where NeoForge applies its
 * poses. Players not working a tool return after one set lookup.
 */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Inject(method = "setupAttackAnimation", at = @At("HEAD"))
    private void prolificpainting$toolPose(LivingEntity entity, float ageInTicks, CallbackInfo ci) {
        ToolPoses.applyHeld((HumanoidModel<?>) (Object) this, entity);
    }
}
