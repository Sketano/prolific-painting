package com.sketano.prolificpainting.gametest;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.compat.distanthorizons.RebuildRequests;
import com.sketano.prolificpainting.network.MovingPaintPayload;
import com.sketano.prolificpainting.painted.PaintedBlock;
import com.sketano.prolificpainting.painted.PaintedBlocks;
import com.sketano.prolificpainting.painting.Coat;
import com.sketano.prolificpainting.painting.FacePaints;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

/** Paint on single faces of blocks that move: it must arrive on the right faces, also when the block is turned. */
public final class FacePaintMoveGameTests {
    private static final String EMPTY = "empty", ROOM = "empty_large";
    private static final BlockPos A = new BlockPos(1, 1, 1);
    private static final int RED = 0xB02E26, BLUE = 0x3C44AA;

    private FacePaintMoveGameTests() {}

    private static void paintFace(GameTestHelper helper, BlockPos relative, Direction face, int color, boolean glow) {
        helper.assertTrue(PaintManager.paintFace(helper.getLevel(), helper.absolutePos(relative), face, color, glow), "The face should take paint");
    }

    /** Red glowing paint on one face, blue on another, the other four bare. */
    private static PaintEntry redAndBlue(Direction red, Direction blue, Block block) {
        return PaintEntry.ofFaces(FacePaints.NONE.with(red, new FacePaints.Face(RED, true)).with(blue, new FacePaints.Face(BLUE, false)), block);
    }

    private static void paintRedAndBlue(GameTestHelper helper, BlockPos relative, Direction red, Direction blue) {
        paintFace(helper, relative, red, RED, true);
        paintFace(helper, relative, blue, BLUE, false);
    }

    private static PaintEntry paintAt(GameTestHelper helper, BlockPos relative) {
        return PaintManager.get(helper.getLevel(), helper.absolutePos(relative));
    }

    @GameTest(template = ROOM, timeoutTicks = 80)
    public static void pistonKeepsFaces(GameTestHelper helper) {
        BlockPos piston = new BlockPos(4, 1, 4), stone = piston.above();
        helper.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.UP));
        helper.setBlock(stone, Blocks.STONE);
        paintRedAndBlue(helper, stone, Direction.NORTH, Direction.UP);
        helper.setBlock(piston.east(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.STONE, stone.above());
            helper.assertValueEqual(paintAt(helper, stone.above()), redAndBlue(Direction.NORTH, Direction.UP, Blocks.STONE), "paint on the pushed stone");
        });
    }

    @GameTest(template = ROOM, timeoutTicks = 100)
    public static void fallingBlockKeepsFaces(GameTestHelper helper) {
        BlockPos start = new BlockPos(2, 5, 2), landing = new BlockPos(2, 1, 2);
        helper.setBlock(landing.below(), Blocks.STONE);
        helper.setBlock(start, Blocks.SAND);
        paintRedAndBlue(helper, start, Direction.WEST, Direction.DOWN);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.SAND, landing);
            helper.assertValueEqual(paintAt(helper, landing), redAndBlue(Direction.WEST, Direction.DOWN, Blocks.SAND), "paint on the landed sand");
        });
    }

    /** Broken with Silk Touch facing east, placed again facing south: the paint stays on the front. */
    @GameTest(template = ROOM)
    public static void silkTouchItemKeepsFacesWhenTurned(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(4, 1, 4), pos = helper.absolutePos(rel);
        BlockState furnace = Blocks.FURNACE.defaultBlockState();
        helper.setBlock(rel, furnace.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        paintRedAndBlue(helper, rel, Direction.EAST, Direction.UP);

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new BlockPos(4, 1, 2).getBottomCenter()));
        ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        player.gameMode.destroyBlock(pos);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
        helper.assertValueEqual(drops.size(), 1, "number of drops");
        ItemStack item = drops.getFirst().getItem().copy();
        drops.forEach(ItemEntity::discard);
        helper.assertValueEqual(item.get(ModContent.paintedBlock.get()).onItem(), redAndBlue(Direction.NORTH, Direction.UP, Blocks.AIR), "paint on the item");

        BlockState south = furnace.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        helper.setBlock(rel, south);
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        PaintedBlocks.onPlaced(player, level, List.of(pos), south);
        helper.assertValueEqual(paintAt(helper, rel), redAndBlue(Direction.SOUTH, Direction.UP, Blocks.FURNACE), "paint on the furnace placed again");
        helper.succeed();
    }

    /** For every way these blocks can face: picking up and placing again gives back the same faces, and the item is always the same. */
    @GameTest(template = EMPTY)
    public static void itemsMatchFacesInEveryDirection(GameTestHelper helper) {
        for (Block block : new Block[]{Blocks.FURNACE, Blocks.OAK_STAIRS, Blocks.OAK_LOG, Blocks.OBSERVER, Blocks.BARREL, Blocks.END_ROD, Blocks.ANVIL, Blocks.STONE}) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                PaintEntry paint = redAndBlue(Direction.NORTH, Direction.UP, block);
                helper.assertValueEqual(PaintedBlock.of(paint, state).placedAs(state), paint, "paint after picking up and placing " + state);
            }
        }
        // The painted face is the one that looks where the block faces; on the item that's always the same face.
        for (Direction facing : Direction.values()) {
            assertItemFace(helper, Blocks.OBSERVER.defaultBlockState().setValue(BlockStateProperties.FACING, facing), facing, Direction.NORTH);
            assertItemFace(helper, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, facing), facing, Direction.UP);
            assertItemFace(helper, Blocks.END_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, facing), facing, Direction.UP);
            assertItemFace(helper, Blocks.STONE.defaultBlockState(), facing, facing);
            if (facing.getAxis() == Direction.Axis.Y) continue;
            assertItemFace(helper, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing), facing, Direction.NORTH);
            assertItemFace(helper, Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing), facing, Direction.EAST);
            assertItemFace(helper, Blocks.ANVIL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing), facing, Direction.SOUTH);
        }
        for (Direction.Axis axis : Direction.Axis.values()) { // an end of a log stays an end
            BlockState log = Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
            Direction end = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
            PaintEntry item = PaintedBlock.of(PaintEntry.ofFaces(FacePaints.NONE.with(end, new FacePaints.Face(RED, false)), Blocks.OAK_LOG), log).onItem();
            helper.assertTrue(item.covers(Direction.UP) || item.covers(Direction.DOWN), "The end of a log along " + axis + " should be an end on the item");
        }
        helper.succeed();
    }

    private static void assertItemFace(GameTestHelper helper, BlockState state, Direction painted, Direction onItem) {
        FacePaints.Face red = new FacePaints.Face(RED, false);
        PaintedBlock item = PaintedBlock.of(PaintEntry.ofFaces(FacePaints.NONE.with(painted, red), state.getBlock()), state);
        helper.assertValueEqual(item.onItem(), PaintEntry.ofFaces(FacePaints.NONE.with(onItem, red), Blocks.AIR), "item paint of " + state);
    }

    /** The furnace shows which way vanilla really turned the build; its painted front has to follow. */
    @GameTest(template = ROOM)
    public static void structuresTurnAndMirrorFaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(A, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        paintRedAndBlue(helper, A, Direction.EAST, Direction.UP);
        CompoundTag tag = save(level, helper.absolutePos(A));

        BlockPos target = helper.absolutePos(new BlockPos(4, 3, 4));
        for (Mirror mirror : Mirror.values()) {
            for (Rotation rotation : Rotation.values()) {
                level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                place(level, tag, target, new StructurePlaceSettings().setMirror(mirror).setRotation(rotation));
                Direction front = level.getBlockState(target).getValue(BlockStateProperties.HORIZONTAL_FACING);
                helper.assertValueEqual(PaintManager.get(level, target), redAndBlue(front, Direction.UP, Blocks.FURNACE), "paint with " + mirror + ", " + rotation);
            }
        }
        helper.succeed();
    }

    /** Structures saved before faces existed have one color per block and still load. */
    @GameTest(template = ROOM)
    public static void oldStructurePaintLoads(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(A, Blocks.STONE);
        paintRedAndBlue(helper, A, Direction.UP, Direction.EAST);
        CompoundTag tag = save(level, helper.absolutePos(A));
        tag.putInt("prolificpainting:paint_version", 1);
        tag.getList("prolificpainting:paint", Tag.TAG_COMPOUND).forEach(paint -> ((CompoundTag) paint).remove("faces"));

        BlockPos target = helper.absolutePos(new BlockPos(4, 3, 4));
        place(level, tag, target, new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90));
        helper.assertValueEqual(PaintManager.get(level, target), new PaintEntry(RED, true, Blocks.STONE), "paint from an old structure");
        helper.succeed();
    }

    private static CompoundTag save(Level level, BlockPos pos) {
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(level, pos, new Vec3i(1, 1, 1), false, null);
        return template.save(new CompoundTag());
    }

    private static void place(ServerLevel level, CompoundTag tag, BlockPos pos, StructurePlaceSettings settings) {
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), tag);
        template.placeInWorld(level, pos, pos, settings, level.getRandom(), Block.UPDATE_CLIENTS);
    }

    /** What items and falling blocks carry: saved and sent whole, and version 1 (one color, no version number) still loads. */
    @GameTest(template = EMPTY)
    public static void carriedPaintIsSavedAndSentWhole(GameTestHelper helper) {
        Coat faces = redAndBlue(Direction.SOUTH, Direction.DOWN, Blocks.STONE).coat(), whole = new Coat(RED, true, null);
        for (Coat coat : new Coat[]{faces, whole}) {
            Tag saved = Coat.CODEC.encodeStart(NbtOps.INSTANCE, coat).getOrThrow();
            helper.assertValueEqual(Coat.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow(), coat, "saved paint");
            ByteBuf buf = Unpooled.buffer();
            Coat.STREAM_CODEC.encode(buf, coat);
            helper.assertValueEqual(Coat.STREAM_CODEC.decode(buf), coat, "sent paint");
            helper.assertValueEqual(buf.readableBytes(), 0, "bytes left over");
        }
        CompoundTag old = new CompoundTag();
        old.putInt("color", RED);
        old.putBoolean("glow", true);
        helper.assertValueEqual(Coat.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow(), whole, "paint saved by version 1");
        helper.assertValueEqual(PaintedBlock.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow(), new PaintedBlock(RED, true), "item saved by version 1");
        helper.succeed();
    }

    /** What players' games are told when a piston moves painted blocks. (Drawing it can only be checked on screen.) */
    @GameTest(template = EMPTY)
    public static void movingPaintIsSentWhole(GameTestHelper helper) {
        MovingPaintPayload payload = new MovingPaintPayload(List.of(
                new MovingPaintPayload.Moved(new BlockPos(-5, 70, 12), redAndBlue(Direction.WEST, Direction.UP, Blocks.STONE).coat()),
                new MovingPaintPayload.Moved(new BlockPos(3, -60, 0), new Coat(BLUE, true, null))));
        ByteBuf buf = Unpooled.buffer();
        MovingPaintPayload.STREAM_CODEC.encode(buf, payload);
        helper.assertValueEqual(MovingPaintPayload.STREAM_CODEC.decode(buf), payload, "sent paint");
        helper.assertValueEqual(buf.readableBytes(), 0, "bytes left over");
        helper.succeed();
    }

    /** Pack makers can make a block whole-block only after it was saved with faces: it gets the main color, never bare or broken paint. */
    @GameTest(template = EMPTY)
    public static void facesOnAWholeBlockOnlyBlockBecomeOneColor(GameTestHelper helper) {
        helper.setBlock(A, Blocks.OAK_TRAPDOOR);
        PaintManager.place(helper.getLevel(), helper.absolutePos(A), redAndBlue(Direction.UP, Direction.EAST, Blocks.OAK_TRAPDOOR));
        helper.assertValueEqual(paintAt(helper, A), new PaintEntry(RED, true, Blocks.OAK_TRAPDOOR), "paint on the trapdoor");
        helper.succeed();
    }

    /** Distant Horizons drops requests for chunks it's busy with; those are sent again, but not forever. */
    @GameTest(template = EMPTY)
    public static void droppedDistantHorizonsRequestsAreRepeated(GameTestHelper helper) {
        RebuildRequests requests = new RebuildRequests();
        var dimension = Level.OVERWORLD;
        long dropped = 1, accepted = 2;
        for (long chunk : new long[]{dropped, accepted}) {
            helper.assertValueEqual(requests.due(dimension, LongSet.of(chunk)).get(chunk), 0, "earlier tries of a changed chunk");
            requests.send(dimension, chunk, 0);
        }
        requests.clear();

        requests.send(dimension, dropped, 0);
        var request = requests.send(dimension, accepted, 0);
        helper.assertTrue(request.mark(5) != 5 && request.mark(5) == request.mark(5), "The hash should change, and stay the same for one request");

        int repeats = 0;
        for (var due = requests.due(dimension, LongSet.of()); !due.isEmpty(); due = requests.due(dimension, LongSet.of())) {
            helper.assertTrue(due.containsKey(dropped) && !due.containsKey(accepted), "Only the dropped request should be repeated");
            requests.send(dimension, dropped, due.get(dropped));
            repeats++;
            helper.assertTrue(repeats < RebuildRequests.MAX_TRIES, "It should give up in the end");
        }
        helper.assertValueEqual(repeats, RebuildRequests.MAX_TRIES - 1, "number of repeats");
        helper.succeed();
    }
}
