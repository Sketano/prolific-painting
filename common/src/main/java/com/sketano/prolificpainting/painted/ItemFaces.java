package com.sketano.prolificpainting.painted;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.GlazedTerracottaBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Matches the faces of a placed block to the faces of its item. An item has no direction, so a
 * furnace painted on its front must stay painted on its front whichever way it's placed again. The
 * item's faces are those of the block's unturned model, which is also what the inventory shows.
 *
 * <p>Blocks turn the way vanilla's blockstate files turn their models: quarter turns around X, then
 * around Y. Blocks that don't face any way (stone, planks...) keep their paint by compass direction.
 *
 * <p>The unturned direction of a block is part of what a saved item means: changing it here would
 * move the paint on items people already have.
 */
final class ItemFaces {
    private ItemFaces() {}

    /** Quarter turns from the unturned model to a placed block. */
    private record Turn(int x, int y) {
        static final Turn NONE = new Turn(0, 0);
    }

    /** Where a face of the item ends up on the placed block. */
    static Direction toBlock(BlockState state, Direction itemFace) {
        Turn turn = turn(state);
        Direction face = itemFace;
        for (int i = 0; i < turn.x; i++) face = face.getClockWise(Direction.Axis.X);
        for (int i = 0; i < turn.y; i++) face = face.getClockWise(Direction.Axis.Y);
        return face;
    }

    /** The opposite of {@link #toBlock}. */
    static Direction toItem(BlockState state, Direction blockFace) {
        Turn turn = turn(state);
        Direction face = blockFace;
        for (int i = 0; i < turn.y; i++) face = face.getCounterClockWise(Direction.Axis.Y);
        for (int i = 0; i < turn.x; i++) face = face.getCounterClockWise(Direction.Axis.X);
        return face;
    }

    private static Turn turn(BlockState state) {
        if (state.hasProperty(BlockStateProperties.AXIS)) { // logs, pillars: made standing up
            return switch (state.getValue(BlockStateProperties.AXIS)) {
                case X -> new Turn(1, 1);
                case Y -> Turn.NONE;
                case Z -> new Turn(1, 0);
            };
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction facing = state.getValue(BlockStateProperties.FACING);
            boolean madeFacingUp = state.getBlock() instanceof BarrelBlock // its default state faces north, its model up
                    || state.getBlock().defaultBlockState().getValue(BlockStateProperties.FACING) == Direction.UP;
            return switch (facing) {
                case UP -> madeFacingUp ? Turn.NONE : new Turn(3, 0);
                case DOWN -> new Turn(madeFacingUp ? 2 : 1, 0);
                default -> new Turn(madeFacingUp ? 1 : 0, quarters(Direction.NORTH, facing));
            };
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return new Turn(0, quarters(madeFacing(state), state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }
        return Turn.NONE;
    }

    /** The way a block's unturned model faces. North in nearly all of vanilla (checked in its 1.21.1 blockstate files). */
    private static Direction madeFacing(BlockState state) {
        return switch (state.getBlock()) {
            case StairBlock ignored -> Direction.EAST;
            case FenceGateBlock ignored -> Direction.SOUTH;
            case AnvilBlock ignored -> Direction.SOUTH;
            case GlazedTerracottaBlock ignored -> Direction.SOUTH;
            case CampfireBlock ignored -> Direction.SOUTH;
            default -> Direction.NORTH;
        };
    }

    /** Clockwise quarter turns from one horizontal direction to another. */
    private static int quarters(Direction from, Direction to) {
        return Math.floorMod(to.get2DDataValue() - from.get2DDataValue(), 4);
    }
}
