package com.sketano.prolificpainting.neoforge.compat.create.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.sketano.prolificpainting.neoforge.compat.create.ContraptionGlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Contraption buffers marked by ContraptionGlow are drawn in Create's own "hybrid" light mode (the
 * brighter of world light and stored light), so glow paint keeps full brightness. Every other buffer
 * is unchanged. One MixinExtras {@code @ModifyExpressionValue} on the mode check, plus a marker
 * field; optional, client only. Targets Create's bundled library (catnip, via Ponder).
 */
@Mixin(targets = "net.createmod.catnip.render.DefaultSuperByteBuffer", remap = false)
public abstract class SuperByteBufferMixin implements ContraptionGlow.KeepsBakedLight {
    @Unique
    private boolean prolificpainting$keepBakedLight;

    @Override
    public void prolificpainting$keepBakedLight() {
        prolificpainting$keepBakedLight = true;
    }

    @ModifyExpressionValue(method = "renderInto(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V",
            at = @At(value = "FIELD", target = "Lnet/createmod/catnip/render/DefaultSuperByteBuffer;hybridLight:Z"))
    private boolean prolificpainting$hybridForGlow(boolean hybrid) {
        return hybrid || prolificpainting$keepBakedLight;
    }
}
