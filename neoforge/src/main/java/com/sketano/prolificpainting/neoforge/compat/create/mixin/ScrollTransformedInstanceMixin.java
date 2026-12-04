package com.sketano.prolificpainting.neoforge.compat.create.mixin;

import com.sketano.prolificpainting.neoforge.compat.flywheel.FlywheelPaint;
import com.simibubi.create.content.processing.burner.ScrollTransformedInstance;
import net.createmod.catnip.render.SpriteShiftEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Painted scrolling parts (belts with Flywheel on): after Create works out the texture scroll, a
 * painted instance gets the same scroll between the gray copies of the sprites, so it keeps showing
 * the painted belt instead of sliding onto other textures (see FlywheelPaint.paintedShift).
 */
@Mixin(value = ScrollTransformedInstance.class, remap = false)
public abstract class ScrollTransformedInstanceMixin {
    @Inject(method = "setSpriteShift(Lnet/createmod/catnip/render/SpriteShiftEntry;FF)Lcom/simibubi/create/content/processing/burner/ScrollTransformedInstance;",
            at = @At("RETURN"))
    private void prolificpainting$paintedScroll(SpriteShiftEntry entry, float factorU, float factorV, CallbackInfoReturnable<ScrollTransformedInstance> cir) {
        ScrollTransformedInstance self = (ScrollTransformedInstance) (Object) this;
        if (!FlywheelPaint.isPainted(self)) return;
        float[] shift = FlywheelPaint.paintedShift(entry.getOriginal(), entry.getTarget());
        if (shift == null) return;
        self.diffU = shift[0];
        self.diffV = shift[1];
    }
}
