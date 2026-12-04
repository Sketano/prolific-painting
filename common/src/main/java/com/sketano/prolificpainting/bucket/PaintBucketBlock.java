package com.sketano.prolificpainting.bucket;

import com.mojang.serialization.MapCodec;
import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.cauldron.PaintCauldronBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A placed paint bucket. Holds up to {@link PaintSettings#PAINT_BUCKET_CAPACITY} levels of one paint;
 * dip tools in it like a cauldron. Right-click with an empty hand to pick it back up (paint kept).
 * Breaking it also drops it with its paint.
 *
 * Everything is in the block state (amount, color, glow, facing), like the paint cauldron: no block
 * entity to sync, and the liquid color is always right when the chunk is drawn.
 */
public class PaintBucketBlock extends Block implements PaintHolderBlock {
    public static final MapCodec<PaintBucketBlock> CODEC = simpleCodec(PaintBucketBlock::new);
    public static final IntegerProperty PAINT = IntegerProperty.create("paint", 0, PaintSettings.PAINT_BUCKET_CAPACITY);
    /** Same shape as the bucket model's body (it's narrower than a block). */
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 8, 11);
    private static final int GLOW_PARTICLE_CHANCE = 4;

    public PaintBucketBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH)
                .setValue(PAINT, 0)
                .setValue(PaintCauldronBlock.COLOR, 0)
                .setValue(PaintCauldronBlock.GLOW, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HorizontalDirectionalBlock.FACING, PAINT, PaintCauldronBlock.COLOR, PaintCauldronBlock.GLOW);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, context.getHorizontalDirection().getOpposite());
        return BucketContents.apply(state, context.getItemInHand());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Needs something solid under its middle, like a candle. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return Block.canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos)
                ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    /** Empty hand: pick the bucket up, paint and all. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            ItemStack bucket = BucketContents.toItem(state);
            level.removeBlock(pos, false);
            if (!player.getInventory().add(bucket)) player.drop(bucket, false);
            level.playSound(null, pos, SoundEvents.LANTERN_BREAK, SoundSource.BLOCKS, 0.6f, 1.3f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Drops itself with its paint (no loot table needed: the paint lives in the state). */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(BucketContents.toItem(state));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return BucketContents.toItem(state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HorizontalDirectionalBlock.FACING, rotation.rotate(state.getValue(HorizontalDirectionalBlock.FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(HorizontalDirectionalBlock.FACING)));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(PaintCauldronBlock.GLOW) && state.getValue(PAINT) > 0 && random.nextInt(GLOW_PARTICLE_CHANCE) == 0) {
            level.addParticle(ParticleTypes.GLOW, pos.getX() + 0.4 + random.nextDouble() * 0.2, pos.getY() + 0.55,
                    pos.getZ() + 0.4 + random.nextDouble() * 0.2, 0, 0.02, 0);
        }
    }

    @Override
    public boolean glowingContents(BlockState state) {
        return state.getValue(PaintCauldronBlock.GLOW);
    }

    static Block block() {
        return ModContent.paintBucketBlock.get();
    }
}
