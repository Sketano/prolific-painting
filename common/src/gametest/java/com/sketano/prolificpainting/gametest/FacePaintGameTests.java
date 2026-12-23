package com.sketano.prolificpainting.gametest;

import com.sketano.prolificpainting.network.PaintChangePayload;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.FacePaintRules;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.painting.PalettedPaint;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Paint on single faces of a block: what each stroke and scrub changes, and that it's kept and sent whole. */
public final class FacePaintGameTests {
    private static final String EMPTY = "empty";
    private static final BlockPos A = new BlockPos(1, 1, 1);
    private static final int RED = 0xB02E26, BLUE = 0x3C44AA;

    private FacePaintGameTests() {}

    private static boolean paintFace(GameTestHelper helper, BlockPos relative, Direction face, int color, boolean glow) {
        return PaintManager.paintFace(helper.getLevel(), helper.absolutePos(relative), face, color, glow);
    }

    private static boolean clearFace(GameTestHelper helper, BlockPos relative, Direction face) {
        return PaintManager.clearFace(helper.getLevel(), helper.absolutePos(relative), face);
    }

    private static PaintEntry paint(GameTestHelper helper, BlockPos relative) {
        return PaintManager.get(helper.getLevel(), helper.absolutePos(relative));
    }

    /** Checks one face: its color, or -1 for bare. */
    private static void assertFace(GameTestHelper helper, PaintEntry paint, Direction face, int color) {
        helper.assertValueEqual(paint != null && paint.covers(face) ? paint.color(face) : -1, color, "color of the " + face + " face");
    }

    @GameTest(template = EMPTY)
    public static void paintingAFaceLeavesTheOthers(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        helper.assertTrue(paintFace(helper, A, Direction.NORTH, RED, true), "The face should take paint");
        helper.assertFalse(paintFace(helper, A, Direction.NORTH, RED, true), "The same paint again changes nothing");
        helper.assertTrue(paintFace(helper, A, Direction.UP, BLUE, false), "Another face should take its own paint");

        PaintEntry paint = paint(helper, A);
        assertFace(helper, paint, Direction.NORTH, RED);
        assertFace(helper, paint, Direction.UP, BLUE);
        for (Direction bare : new Direction[]{Direction.DOWN, Direction.SOUTH, Direction.WEST, Direction.EAST}) assertFace(helper, paint, bare, -1);
        helper.assertTrue(paint.glow(Direction.NORTH) && !paint.glow(Direction.UP), "Only the north face has glow paint");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void faceOnFullyPaintedBlockChangesOnlyThatFace(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(A), RED);
        helper.assertFalse(paintFace(helper, A, Direction.EAST, RED, false), "It already has that paint there");
        helper.assertTrue(paintFace(helper, A, Direction.EAST, BLUE, false), "The face should take the new paint");
        for (Direction face : Direction.values()) assertFace(helper, paint(helper, A), face, face == Direction.EAST ? BLUE : RED);

        // All six alike again: plain whole-block paint, stored exactly as if painted with the brush.
        paintFace(helper, A, Direction.EAST, RED, false);
        helper.assertValueEqual(paint(helper, A), new PaintEntry(RED, false, Blocks.STONE), "paint with six equal faces");

        // The regular brush paints over separate faces.
        paintFace(helper, A, Direction.UP, BLUE, false);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(A), BLUE);
        helper.assertValueEqual(paint(helper, A), new PaintEntry(BLUE, false, Blocks.STONE), "paint after the regular brush");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void scrubbingRemovesOneFaceOrAWholeCoat(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        paintFace(helper, A, Direction.UP, RED, false);
        paintFace(helper, A, Direction.WEST, BLUE, false);
        helper.assertFalse(clearFace(helper, A, Direction.DOWN), "A bare face has nothing to scrub");
        helper.assertTrue(clearFace(helper, A, Direction.UP), "The painted face should be scrubbed");
        assertFace(helper, paint(helper, A), Direction.UP, -1);
        assertFace(helper, paint(helper, A), Direction.WEST, BLUE);
        helper.assertTrue(clearFace(helper, A, Direction.WEST), "The last face should be scrubbed");
        helper.assertTrue(paint(helper, A) == null, "No paint should be left");

        PaintManager.paint(helper.getLevel(), helper.absolutePos(A), RED);
        helper.assertTrue(clearFace(helper, A, Direction.UP), "A block painted whole should be scrubbed");
        helper.assertTrue(paint(helper, A) == null, "A block painted whole is scrubbed whole");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void blocksWithoutSeparateFacesArePaintedWhole(GameTestHelper helper) {
        helper.setBlock(A.below(), Blocks.STONE);
        helper.setBlock(A, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(A.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        helper.assertTrue(paintFace(helper, A, Direction.NORTH, RED, false), "The door should take paint");
        PaintEntry whole = new PaintEntry(RED, false, Blocks.OAK_DOOR);
        helper.assertValueEqual(paint(helper, A), whole, "paint on the door's lower half");
        helper.assertValueEqual(paint(helper, A.above()), whole, "paint on the door's upper half");

        for (Block block : new Block[]{Blocks.OAK_TRAPDOOR, Blocks.RED_BED, Blocks.POPPY, Blocks.CHEST, Blocks.PISTON, Blocks.VINE}) {
            helper.assertFalse(FacePaintRules.allowsFaces(block.defaultBlockState()), block + " should be painted whole");
        }
        for (Block block : new Block[]{Blocks.STONE, Blocks.GLASS, Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.FURNACE, Blocks.CHERRY_LEAVES}) {
            helper.assertTrue(FacePaintRules.allowsFaces(block.defaultBlockState()), block + " should allow paint per face");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void facesStayWhenTheBlockTurnsIntoAnother(GameTestHelper helper) {
        helper.setBlock(A, Blocks.COPPER_BLOCK);
        paintFace(helper, A, Direction.SOUTH, RED, false);
        helper.setBlock(A, Blocks.EXPOSED_COPPER); // what oxidizing does
        PaintEntry paint = paint(helper, A);
        assertFace(helper, paint, Direction.SOUTH, RED);
        assertFace(helper, paint, Direction.UP, -1);
        helper.assertValueEqual(paint.block(), Blocks.EXPOSED_COPPER, "block the paint belongs to");

        helper.setBlock(A, Blocks.AIR);
        helper.setBlock(A, Blocks.STONE);
        paintFace(helper, A, Direction.UP, BLUE, false);
        assertFace(helper, paint(helper, A), Direction.SOUTH, -1); // nothing left over from the copper
        helper.succeed();
    }

    /** Where only one color fits: the top, or else the most common side, or else the bottom. Maps only see the top. */
    @GameTest(template = EMPTY)
    public static void oneColorStandsForTheBlock(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(A);
        var bare = Blocks.STONE.defaultMapColor();

        paintFace(helper, A, Direction.DOWN, 0x123456, false);
        helper.assertValueEqual(paint(helper, A).color(), 0x123456, "main color with only the bottom painted");
        paintFace(helper, A, Direction.NORTH, RED, false);
        paintFace(helper, A, Direction.WEST, BLUE, false);
        paintFace(helper, A, Direction.EAST, BLUE, false);
        helper.assertValueEqual(paint(helper, A).color(), BLUE, "main color from the sides");
        helper.assertValueEqual(level.getBlockState(pos).getMapColor(level, pos), bare, "map color with a bare top");

        int lime = DyeColor.LIME.getTextureDiffuseColor() & 0xFFFFFF;
        paintFace(helper, A, Direction.UP, lime, false);
        helper.assertValueEqual(paint(helper, A).color(), lime, "main color with the top painted");
        helper.assertValueEqual(level.getBlockState(pos).getMapColor(level, pos), DyeColor.LIME.getMapColor(), "map color with a painted top");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void paintFaceCommandPaintsOneFace(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        BlockPos pos = helper.absolutePos(A);
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(helper.getLevel()).withSuppressedOutput(),
                "prolificpainting paintface " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " east red glow");
        PaintEntry paint = paint(helper, A);
        assertFace(helper, paint, Direction.EAST, DyeColor.RED.getTextureDiffuseColor() & 0xFFFFFF);
        assertFace(helper, paint, Direction.UP, -1);
        helper.assertTrue(paint.glow(Direction.EAST), "The face should have glow paint");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void facePaintIsSavedAndSentWhole(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        paintFace(helper, A, Direction.DOWN, RED, true);
        paintFace(helper, A, Direction.EAST, BLUE, false);
        PaintEntry faces = paint(helper, A), whole = new PaintEntry(RED, false, Blocks.STONE);
        BlockPos other = new BlockPos(2, -60, 9);

        ChunkPaintData data = new ChunkPaintData();
        data.put(A, faces);
        data.put(other, whole);
        CompoundTag saved = (CompoundTag) ChunkPaintData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        helper.assertTrue(ChunkPaintData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().view().equals(data.view()), "Face paint should load as it was saved");

        Int2ObjectOpenHashMap<PaintEntry> changes = new Int2ObjectOpenHashMap<>(data.view());
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        PaintChangePayload.STREAM_CODEC.encode(buf, new PaintChangePayload(new ChunkPos(0, 0), PalettedPaint.of(changes)));
        Int2ObjectOpenHashMap<PaintEntry> arrived = new Int2ObjectOpenHashMap<>();
        PaintChangePayload.STREAM_CODEC.decode(buf).changes().forEach(arrived::put);
        helper.assertTrue(arrived.equals(changes) && buf.readableBytes() == 0, "Face paint should arrive as it was sent");

        // Version 3 had no faces: its paint is whole-block paint.
        saved.putInt("version", 3);
        saved.getList("palette", Tag.TAG_COMPOUND).forEach(paint -> ((CompoundTag) paint).remove("faces"));
        ChunkPaintData old = ChunkPaintData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertValueEqual(old.get(other), whole, "paint saved by version 3");
        helper.assertTrue(old.get(A).faces() == null, "Paint without faces covers the whole block");
        helper.succeed();
    }
}
