package com.sketano.prolificpainting.neoforge.compat.create.mixin;

import com.sketano.prolificpainting.neoforge.compat.create.ContraptionPaintHolder;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.render.ClientContraption;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Points a contraption's render world at the contraption's paint, so moving blocks are drawn painted. */
@Mixin(ClientContraption.class)
public abstract class ClientContraptionMixin {
    @Shadow
    @Final
    private VirtualRenderWorld renderLevel;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void prolificpainting$linkPaint(Contraption contraption, CallbackInfo ci) {
        ContraptionPaintHolder holder = (ContraptionPaintHolder) contraption;
        // Looked up each time, so paint re-synced with the contraption is picked up.
        ((ContraptionPaintHolder.RenderLevel) renderLevel).prolificpainting$setPaint(pos -> holder.prolificpainting$paint().get(pos));
    }
}
