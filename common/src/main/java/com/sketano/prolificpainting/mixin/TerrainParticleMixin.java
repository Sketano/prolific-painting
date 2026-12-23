package com.sketano.prolificpainting.mixin;

import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.client.PaintedParticle;
import com.sketano.prolificpainting.painting.client.PaintedParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Painted break and mining particles (see painting/client/PaintedParticles). Neither loader has an
 * event for block particles: NeoForge only lets a block replace its own break particles, one block
 * type at a time, and Fabric has nothing. So this colours the particle at the end of the
 * constructor every break and mining particle goes through. Unpainted blocks cost one map lookup
 * per particle, and nothing at all while no paint is loaded. Extends TextureSheetParticle (the
 * target's parent) only to reach the inherited colour fields and setSprite.
 */
@Mixin(TerrainParticle.class)
abstract class TerrainParticleMixin extends TextureSheetParticle implements PaintedParticle {
    @Unique
    private boolean prolificpainting$painted;
    @Unique
    private boolean prolificpainting$glow;

    private TerrainParticleMixin(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z); // never called: Mixin needs a constructor to compile against
    }

    @Inject(method = "<init>(Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDDLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V",
            at = @At("TAIL"))
    private void prolificpainting$paint(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                        BlockState state, BlockPos pos, CallbackInfo ci) {
        PaintEntry paint = PaintedParticles.paintAt(state, pos);
        if (paint == null) return;
        Direction face = PaintedParticles.faceAt(pos, x, y, z);
        if (!paint.covers(face)) return;
        int rgb = paint.color(face);
        boolean glow = paint.glow(face);
        // Replaces vanilla's block tint (grass, leaves), as painted blocks do.
        rCol = PaintedParticles.channel((rgb >> 16) & 0xFF, glow);
        gCol = PaintedParticles.channel((rgb >> 8) & 0xFF, glow);
        bCol = PaintedParticles.channel(rgb & 0xFF, glow);
        prolificpainting$painted = true;
        prolificpainting$glow = glow;
        prolificpainting$repaint();
    }

    @Override
    public void prolificpainting$repaint() {
        if (prolificpainting$painted) setSprite(PaintedParticles.sprite(sprite));
    }

    /** Glow paint's particles glow, like the block they came from. */
    @Inject(method = "getLightColor", at = @At("HEAD"), cancellable = true)
    private void prolificpainting$glow(float partialTick, CallbackInfoReturnable<Integer> cir) {
        if (prolificpainting$glow) cir.setReturnValue(LightTexture.FULL_BRIGHT);
    }
}
