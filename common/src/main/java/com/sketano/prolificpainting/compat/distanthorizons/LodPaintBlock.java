package com.sketano.prolificpainting.compat.distanthorizons;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Stand-in block that only exists inside Distant Horizons' LOD data, never in the world.
 *
 * <p>DH stores distant terrain as "block state + biome" per spot, and saves and syncs that itself.
 * Paint isn't a block state, so while DH turns a chunk into LOD data we swap painted blocks for this
 * block (see {@code DhCompat}), with the paint's dye and glow as properties. DH then saves it, sends
 * it from server to clients, and asks us for its color like any other block.
 *
 * <p>One state per dye and glow (32 with vanilla dyes). Always registered, with or without DH, so
 * the block registry is the same on every client and server.
 */
public class LodPaintBlock extends Block {
    public static final EnumProperty<DyeColor> DYE = EnumProperty.create("dye", DyeColor.class);
    public static final BooleanProperty GLOW = BooleanProperty.create("glow");

    public LodPaintBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(DYE, DyeColor.WHITE).setValue(GLOW, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DYE, GLOW);
    }
}
