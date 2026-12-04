package com.sketano.prolificpainting.bucket;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.cauldron.PaintCauldronBlock;
import com.sketano.prolificpainting.color.PaintColors;
import com.sketano.prolificpainting.tools.PaintLoad;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Converts paint-bucket contents between the item (a {@link PaintLoad} whose amount is in
 * cauldron levels) and the placed block (block state). Paint in a bucket always came from a
 * cauldron, so its color is one of the {@link PaintColors}.
 *
 * <p>A tool can also paint straight from a bucket held in the other hand. It then opens one level
 * at a time ({@link PaintSettings#bucketStrokesPerLevel} strokes) and the strokes left in that level
 * are kept in a second component ({@code bucket_open}). An opened level isn't a whole level any
 * more: it can't be poured into a cauldron and is lost when the bucket is placed (rounding up there
 * would make free paint by placing and picking the bucket up again).
 */
public final class BucketContents {
    private BucketContents() {}

    /** Item form of a placed bucket. */
    public static ItemStack toItem(BlockState state) {
        ItemStack stack = new ItemStack(ModContent.paintBucket.get());
        int levels = state.getValue(PaintBucketBlock.PAINT);
        if (levels > 0) {
            int index = state.getValue(PaintCauldronBlock.COLOR);
            stack.set(ModContent.paint.get(), new PaintLoad(PaintColors.rgb(index), PaintColors.dye(index).getName(),
                    state.getValue(PaintCauldronBlock.GLOW), levels));
        }
        return stack;
    }

    /** Block form: copies the item's paint into a bucket block state. */
    public static BlockState apply(BlockState state, ItemStack stack) {
        PaintLoad paint = stack.get(ModContent.paint.get());
        if (paint == null || paint.amount() <= 0) return state.setValue(PaintBucketBlock.PAINT, 0);
        return state.setValue(PaintBucketBlock.PAINT, Mth.clamp(paint.amount(), 0, PaintSettings.PAINT_BUCKET_CAPACITY))
                .setValue(PaintCauldronBlock.COLOR, colorIndex(paint))
                .setValue(PaintCauldronBlock.GLOW, paint.glow());
    }

    /** Index into PaintColors for a load, found by dye name (falls back to the first color). */
    public static int colorIndex(PaintLoad paint) {
        DyeColor dye = DyeColor.byName(paint.dyeName(), null);
        return dye == null ? 0 : PaintColors.indexOf(dye);
    }

    /** The bucket's paint, including a bucket whose only paint is an opened level, or null if it has none. */
    @Nullable
    public static PaintLoad paint(ItemStack bucket) {
        PaintLoad paint = bucket.get(ModContent.paint.get());
        return paint == null || (paint.amount() <= 0 && open(bucket) <= 0) ? null : paint;
    }

    /** Strokes left in the opened level (0 if none is open). */
    public static int open(ItemStack bucket) {
        return Math.min(bucket.getOrDefault(ModContent.bucketOpen.get(), 0), PaintSettings.bucketStrokesPerLevel);
    }

    /** Everything a tool could still paint from this bucket, in strokes. */
    public static int strokes(ItemStack bucket) {
        PaintLoad paint = paint(bucket);
        return paint == null ? 0 : paint.amount() * PaintSettings.bucketStrokesPerLevel + open(bucket);
    }

    /** Takes {@code strokes} out of the bucket, opening whole levels as needed. */
    public static void draw(ItemStack bucket, int strokes) {
        PaintLoad paint = bucket.get(ModContent.paint.get());
        if (paint == null || strokes <= 0) return;
        int levels = paint.amount();
        int open = open(bucket) - strokes;
        while (open < 0 && levels > 0) {
            levels--;
            open += PaintSettings.bucketStrokesPerLevel;
        }
        open = Math.max(open, 0);
        if (open > 0) bucket.set(ModContent.bucketOpen.get(), open);
        else bucket.remove(ModContent.bucketOpen.get());
        setLevels(bucket, paint, levels);
    }

    /** The bucket's whole levels as a load with {@code amount} = levels, or null if there are none. */
    @Nullable
    public static PaintLoad levels(ItemStack bucket) {
        PaintLoad paint = bucket.get(ModContent.paint.get());
        return paint == null || paint.amount() <= 0 ? null : paint;
    }

    /**
     * Sets the bucket item's level count. An opened level of a different paint is poured out (so two
     * colors never mix); the paint itself is removed once no whole or opened level is left.
     */
    public static void setLevels(ItemStack bucket, PaintLoad paint, int levels) {
        PaintLoad before = bucket.get(ModContent.paint.get());
        if (before != null && !before.samePaint(paint)) bucket.remove(ModContent.bucketOpen.get());
        int clamped = Math.max(0, Math.min(levels, PaintSettings.PAINT_BUCKET_CAPACITY));
        if (clamped == 0 && open(bucket) <= 0) {
            bucket.remove(ModContent.paint.get());
            bucket.remove(ModContent.bucketOpen.get());
        } else {
            bucket.set(ModContent.paint.get(), paint.withAmount(clamped));
        }
    }
}
