package com.sketano.prolificpainting.neoforge.mixin;

import com.sketano.prolificpainting.painting.client.PaintedParticle;
import net.minecraft.client.particle.TerrainParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NeoForge picks a block particle's texture a second time right after making it (updateSprite, its
 * own addition to TerrainParticle), which would undo the paintable texture the shared
 * TerrainParticleMixin chose. No event runs there, so this puts it back. Painted particles only.
 */
@Mixin(TerrainParticle.class)
abstract class TerrainParticleSpriteMixin {
    @Inject(method = "updateSprite", at = @At("RETURN"))
    private void prolificpainting$repaint(CallbackInfoReturnable<TerrainParticle> cir) {
        ((PaintedParticle) this).prolificpainting$repaint();
    }
}
