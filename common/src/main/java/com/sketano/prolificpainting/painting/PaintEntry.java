package com.sketano.prolificpainting.painting;

import net.minecraft.world.level.block.Block;

/**
 * Paint on one block.
 *
 * @param color 0xRRGGBB
 * @param glow  glow paint: drawn at full brightness in the dark (gives off no light)
 * @param block the block that was painted. If a different block is at that spot now, the paint is stale
 *              and ignored. This catches every way a block can change without hooking each one.
 */
public record PaintEntry(int color, boolean glow, Block block) {}
