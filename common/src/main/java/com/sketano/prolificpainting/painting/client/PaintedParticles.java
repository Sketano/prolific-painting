package com.sketano.prolificpainting.painting.client;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.ClientPaintCache;
import com.sketano.prolificpainting.client.texture.PaintableSprites;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintFamilies;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Painted break and mining particles (Sketano, Dec 4): the bits that fly off a painted block wear
 * its paint, drawn from the same paintable texture as the block, and glow paint's bits glow.
 * Vanilla's block particles are made in one place that knows the block's position (see
 * mixin/TerrainParticleMixin); this class holds what that hook does. Sprinting and landing
 * particles don't know which block they came from in 1.21.1, so they stay unpainted.
 * Client option paintedParticles.
 */
public final class PaintedParticles {
    private PaintedParticles() {}

    /** Vanilla darkens block particles to this much of the texture's colour; painted ones keep that look. */
    private static final float VANILLA_PARTICLE_SHADE = 0.6f;

    /** The paint a particle of {@code state} at {@code pos} should wear, or null (no paint, or option off). */
    @Nullable
    public static PaintEntry paintAt(BlockState state, @Nullable BlockPos pos) {
        if (!PaintSettings.paintedParticles || pos == null) return null;
        PaintEntry paint = ClientPaintCache.get(pos); // one map lookup; nothing when no paint is loaded
        return paint != null && PaintFamilies.keepsPaint(paint.block(), state) ? paint : null;
    }

    /** The face of the block that a particle starting at x, y, z comes from (the nearest one). */
    public static Direction faceAt(BlockPos pos, double x, double y, double z) {
        return Direction.getNearest(x - pos.getX() - 0.5, y - pos.getY() - 0.5, z - pos.getZ() - 0.5);
    }

    /**
     * One colour channel of a painted particle (0..1), from the paint's 0..255 channel. Glow paint
     * skips vanilla's darkening, as glowing blocks skip shading: darkened, its particles looked dull
     * next to the glowing block even at full light (Sketano's test, Dec 4).
     */
    public static float channel(int value, boolean glow) {
        return (glow ? 1f : VANILLA_PARTICLE_SHADE) * value / 255f;
    }

    /** The paintable copy of the particle's texture (the texture itself if it has none: then it's only tinted). */
    public static TextureAtlasSprite sprite(TextureAtlasSprite original) {
        return PaintableSprites.paintable(original);
    }
}
