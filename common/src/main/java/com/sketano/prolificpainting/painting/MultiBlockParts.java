package com.sketano.prolificpainting.painting;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Finds the other half of blocks that are really one object spread over two spaces, so painting
 * one half paints the whole thing. Uses vanilla's shared block properties instead of a list of
 * blocks, so modded doors, tall plants and beds that use the same properties work too.
 */
public final class MultiBlockParts {
    private MultiBlockParts() {}

    /** Other positions belonging to the same object (not including {@code pos}). Usually empty. */
    public static List<BlockPos> otherParts(Level level, BlockPos pos, BlockState state) {
        BlockPos other = null;
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            // Doors, tall flowers, tall grass, large ferns, small dripleaf...
            other = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        } else if (state.hasProperty(BlockStateProperties.BED_PART) && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            other = pos.relative(BedBlock.getConnectedDirection(state));
        } else if (state.getBlock() instanceof PistonBaseBlock || state.getBlock() instanceof PistonHeadBlock) {
            // An extended piston and its head are one object (GitHub #2): base and head are different
            // blocks, so the same-block check below doesn't fit them.
            return pistonPart(level, pos, state);
        }
        // Only if the other half really is the same object (half-broken or odd setups are left alone).
        if (other != null && level.isLoaded(other) && level.getBlockState(other).is(state.getBlock())) {
            return List.of(other);
        }
        return List.of();
    }

    /** The head of an extended piston, or the base of a head; empty unless they face the same way and match up. */
    private static List<BlockPos> pistonPart(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(BlockStateProperties.FACING);
        boolean isBase = state.getBlock() instanceof PistonBaseBlock;
        if (isBase && !state.getValue(PistonBaseBlock.EXTENDED)) return List.of();
        BlockPos other = isBase ? pos.relative(facing) : pos.relative(facing.getOpposite());
        if (!level.isLoaded(other)) return List.of();
        BlockState otherState = level.getBlockState(other);
        boolean matches = isBase
                ? otherState.getBlock() instanceof PistonHeadBlock
                : otherState.getBlock() instanceof PistonBaseBlock && otherState.getValue(PistonBaseBlock.EXTENDED);
        return matches && otherState.getValue(BlockStateProperties.FACING) == facing ? List.of(other) : List.of();
    }
}
