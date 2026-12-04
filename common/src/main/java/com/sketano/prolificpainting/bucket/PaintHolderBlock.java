package com.sketano.prolificpainting.bucket;

import net.minecraft.world.level.block.state.BlockState;

/**
 * Blocks that hold liquid paint (paint cauldron, paint bucket). When the paint is glow paint, the
 * renderer draws their liquid surface at full brightness.
 */
public interface PaintHolderBlock {
    boolean glowingContents(BlockState state);
}
