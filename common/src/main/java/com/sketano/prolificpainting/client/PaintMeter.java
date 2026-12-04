package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.bucket.BucketContents;
import com.sketano.prolificpainting.tools.PaintLoad;
import com.sketano.prolificpainting.tools.PaintTools;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Paint meter (Nov 30, Sketano): a bar on paint tools, palettes and buckets in slots, where
 * vanilla's durability bar goes. Its length is how much paint is left (so it doesn't rely on color
 * alone); it's drawn in the paint's color. The vanilla brush keeps its archaeology wear bar: when
 * that bar shows, the meter sits just above it. Client option showPaintMeter.
 */
public final class PaintMeter {
    private PaintMeter() {}

    private static final int WIDTH = 13;
    /** Very dark paint would vanish on the bar's black background: it's lifted to at least this brightness. */
    private static final int MIN_CHANNEL = 0x50;

    /** Draws the meter for this stack, if it has paint. Always returns false (nothing to redraw). */
    public static boolean render(GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (!PaintSettings.showPaintMeter) return false;
        PaintLoad paint;
        float fraction;
        if (stack.is(ModContent.paintBucket.get())) {
            paint = BucketContents.paint(stack);
            fraction = BucketContents.strokes(stack) / (float) (PaintSettings.PAINT_BUCKET_CAPACITY * PaintSettings.bucketStrokesPerLevel);
        } else if (stack.is(ModContent.palette.get())) {
            paint = PaintTools.paletteSelection(stack);
            fraction = paint == null ? 0 : paint.amount() / (float) PaintSettings.paletteStrokesPerSlot;
        } else {
            paint = stack.get(ModContent.paint.get());
            fraction = paint == null ? 0 : paint.amount() / (float) PaintTools.capacity(stack);
        }
        if (paint == null || fraction <= 0) return false;
        int filled = Mth.clamp(Math.round(WIDTH * fraction), 1, WIDTH);
        int left = x + 2;
        int top = y + (stack.isBarVisible() ? 11 : 13); // above the brush's own wear bar
        graphics.fill(RenderType.guiOverlay(), left, top, left + WIDTH, top + 2, 0xFF000000);
        graphics.fill(RenderType.guiOverlay(), left, top, left + filled, top + 1, 0xFF000000 | visible(paint.color()));
        return false;
    }

    private static int visible(int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        if (max >= MIN_CHANNEL) return rgb & 0xFFFFFF;
        int lift = MIN_CHANNEL - max;
        return ((r + lift) << 16) | ((g + lift) << 8) | (b + lift);
    }
}
