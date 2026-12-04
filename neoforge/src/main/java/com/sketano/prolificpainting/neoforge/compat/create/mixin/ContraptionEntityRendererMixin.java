package com.sketano.prolificpainting.neoforge.compat.create.mixin;

import com.sketano.prolificpainting.neoforge.compat.create.ContraptionGlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Marks the stretch where Create builds a contraption's buffer (without Flywheel), so glow paint
 * keeps its brightness there: see ContraptionGlow. No event covers this. Two small injections at the
 * start and end of that one method; optional, client only.
 */
@Mixin(targets = "com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer", remap = false)
public abstract class ContraptionEntityRendererMixin {
    @Inject(method = "buildStructureBuffer", at = @At("HEAD"))
    private static void prolificpainting$startBuild(CallbackInfoReturnable<Object> cir) {
        ContraptionGlow.startBuild();
    }

    @Inject(method = "buildStructureBuffer", at = @At("RETURN"))
    private static void prolificpainting$endBuild(CallbackInfoReturnable<Object> cir) {
        ContraptionGlow.endBuild(cir.getReturnValue());
    }
}
