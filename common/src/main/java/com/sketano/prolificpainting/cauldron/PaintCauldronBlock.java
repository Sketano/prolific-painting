package com.sketano.prolificpainting.cauldron;

import com.mojang.serialization.MapCodec;
import com.sketano.prolificpainting.color.PaintColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * A cauldron of paint: 1-3 levels like a water cauldron, plus which paint color it holds.
 *
 * The color is part of the block state (an index into {@link PaintColors}) rather than a block
 * entity: no extra data to sync, and the liquid's color is always right when the chunk is drawn.
 * If a dye mod is removed later, cauldrons of its colors fall back to the first color instead of
 * breaking the world.
 *
 * Rain and dripstone don't fill it (precipitation type NONE). Burning entities that jump in are
 * put out and use up a level, like with water.
 */
public class PaintCauldronBlock extends LayeredCauldronBlock implements com.sketano.prolificpainting.bucket.PaintHolderBlock {
    public static final IntegerProperty COLOR = IntegerProperty.create("color", 0, Math.max(1, PaintColors.count() - 1));
    /** Glow paint (a glow ink sac was added). */
    public static final BooleanProperty GLOW = BooleanProperty.create("glow");
    private static final int GLOW_PARTICLE_CHANCE = 3;
    public static final MapCodec<PaintCauldronBlock> CODEC = simpleCodec(PaintCauldronBlock::new);
    /** Empty on purpose: all paint interactions go through loader events (see PaintInteractions). */
    private static final CauldronInteraction.InteractionMap INTERACTIONS = CauldronInteraction.newInteractionMap("prolificpainting_paint");

    public PaintCauldronBlock(Properties properties) {
        super(Biome.Precipitation.NONE, INTERACTIONS, properties);
        registerDefaultState(defaultBlockState().setValue(COLOR, 0).setValue(GLOW, false));
    }

    public static BlockState withPaint(Block block, int level, int colorIndex, boolean glow) {
        return block.defaultBlockState().setValue(LEVEL, level).setValue(COLOR, colorIndex).setValue(GLOW, glow);
    }

    @Override
    public boolean glowingContents(BlockState state) {
        return state.getValue(GLOW);
    }

    /** Glow paint shows the occasional glow particle, so you can tell it apart at a glance. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(GLOW) && random.nextInt(GLOW_PARTICLE_CHANCE) == 0) {
            level.addParticle(ParticleTypes.GLOW, pos.getX() + 0.2 + random.nextDouble() * 0.6,
                    pos.getY() + getContentHeight(state), pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.02, 0);
        }
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public MapCodec<LayeredCauldronBlock> codec() {
        return (MapCodec) CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COLOR, GLOW);
    }

    /** Middle-click gives a plain cauldron, the same as for water cauldrons. */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(Items.CAULDRON);
    }
}
