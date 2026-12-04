package com.sketano.prolificpainting.compat.distanthorizons;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.color.PaintColors;
import com.sketano.prolificpainting.painting.PaintEntry;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Paint ↔ {@link LodPaintBlock} state, and the color DH should draw it with. No DH classes here.
 * Thread-safe: called from DH's worker threads.
 */
public final class LodPaint {
    private LodPaint() {}

    public static BlockState stateFor(PaintEntry paint) {
        DyeColor dye = PaintColors.closestDye(paint.color());
        return ModContent.lodPaintBlock.get().defaultBlockState()
                .setValue(LodPaintBlock.DYE, dye)
                .setValue(LodPaintBlock.GLOW, paint.glow());
    }

    /**
     * ARGB for DH. Painted textures are grayscale copies brightened to an average of
     * {@code paintBrightness}, then tinted, so on average a painted block is paint × brightness.
     * Same idea as DH's own colors, which are texture averages.
     */
    public static int lodColor(BlockState state) {
        int rgb = state.getValue(LodPaintBlock.DYE).getTextureDiffuseColor();
        float k = (float) Mth.clamp(PaintSettings.paintBrightness, PaintSettings.MIN_PAINT_BRIGHTNESS, PaintSettings.MAX_PAINT_BRIGHTNESS);
        int r = Math.round(((rgb >> 16) & 0xFF) * k), g = Math.round(((rgb >> 8) & 0xFF) * k), b = Math.round((rgb & 0xFF) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
