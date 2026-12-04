package com.sketano.prolificpainting.painting;

import com.sketano.prolificpainting.ProlificPainting;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One global rule for when a block change keeps the paint.
 *
 * Many interactions swap a block for a different one in place: filling a cauldron, putting a
 * flower in a pot, copper oxidizing, concrete powder hardening, grass spreading onto dirt. The
 * object is still there, so the paint stays. Paint is lost only when the object is really gone:
 * - the block becomes air (broken, exploded, burned, moved away), or
 * - liquid flows in and takes its place, or
 * - the painted block was "replaceable" (short grass, snow layers...) and something else was put there, or
 * - the new block is only a stand-in for a block on the move (vanilla's moving piston block, in the
 *   tag {@code prolificpainting:never_keeps_paint}). Without this, paint would ride the stand-in and
 *   land on whatever arrives at that spot next (e.g. the piston head). Paint that should travel
 *   with a moved block is carried separately ({@link PistonPaint}, Create contraptions).
 *
 * Used by the server (to keep or clear paint) and by the client renderer (so a painted block
 * doesn't flash unpainted in the moment between the block change and the paint update).
 */
public final class PaintFamilies {
    private PaintFamilies() {}

    /** Blocks that never take over paint from the block they replaced. Pack makers can add to it. */
    public static final TagKey<Block> NEVER_KEEPS_PAINT = TagKey.create(Registries.BLOCK, ProlificPainting.id("never_keeps_paint"));

    /** True if paint put on {@code painted} should still apply now that the block is {@code current}. */
    public static boolean keepsPaint(Block painted, BlockState current) {
        if (current.getBlock() == painted) return true;
        if (current.isAir() || current.getBlock() instanceof LiquidBlock) return false;
        if (current.is(NEVER_KEEPS_PAINT)) return false;
        return !painted.defaultBlockState().canBeReplaced();
    }
}
