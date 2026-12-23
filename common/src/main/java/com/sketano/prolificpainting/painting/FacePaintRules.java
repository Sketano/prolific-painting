package com.sketano.prolificpainting.painting;

import com.sketano.prolificpainting.ProlificPainting;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Which blocks can have paint on separate faces. The others are always painted whole. */
public final class FacePaintRules {
    private FacePaintRules() {}

    /** Blocks that are always painted whole. Pack makers can add to it. */
    public static final TagKey<Block> WHOLE_BLOCK_PAINT = TagKey.create(Registries.BLOCK, ProlificPainting.id("whole_block_paint"));

    public static boolean allowsFaces(BlockState state) {
        // Drawn by special code (chests, signs, heads...): there are no block faces to tell apart.
        if (state.getRenderShape() != RenderShape.MODEL) return false;
        // One object in two spaces (doors, beds, tall plants): painted as one, see MultiBlockParts.
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || state.hasProperty(BlockStateProperties.BED_PART)) return false;
        // Flowers, saplings, crops and most modded plants: crossed planes, not faces.
        if (state.getBlock() instanceof BushBlock) return false;
        return !state.is(WHOLE_BLOCK_PAINT);
    }
}
