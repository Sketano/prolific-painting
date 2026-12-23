package com.sketano.prolificpainting.gametest;

import com.sketano.prolificpainting.network.ChunkPaintPayload;
import com.sketano.prolificpainting.network.PaintChangePayload;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.painting.PaintSnapshot;
import com.sketano.prolificpainting.painting.PaintSync;
import com.sketano.prolificpainting.painting.PalettedPaint;
import com.sketano.prolificpainting.platform.Services;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

/** How paint is saved, sent and kept on the client. Painted worlds must keep loading, whatever version saved them. */
public final class PaintStorageGameTests {
    private static final String EMPTY = "empty";
    private static final int RED = 0xB02E26, BLUE = 0x3C44AA;
    /** Below zero, where the packed position is negative. */
    private static final BlockPos DEEP = new BlockPos(15, -64, 7);
    private static final BlockPos LOW = new BlockPos(3, 5, 12);
    private static final BlockPos HIGH = new BlockPos(0, 319, 15);

    private PaintStorageGameTests() {}

    // --- Saving ---

    /** One block as versions 1 and 2 saved it. Those versions never wrote their number. */
    private static CompoundTag oldEntry(BlockPos pos, int color, String block) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("pos", ChunkPaintData.pack(pos));
        tag.putInt("color", color);
        tag.putString("block", block);
        return tag;
    }

    private static ChunkPaintData load(Tag tag) {
        return ChunkPaintData.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }

    private static CompoundTag save(ChunkPaintData data) {
        return (CompoundTag) ChunkPaintData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
    }

    @GameTest(template = EMPTY)
    public static void paintSavedByOlderVersionsStillLoads(GameTestHelper helper) {
        ListTag entries = new ListTag();
        entries.add(oldEntry(DEEP, RED, "minecraft:stone")); // version 1: no glow
        CompoundTag glowing = oldEntry(LOW, BLUE, "minecraft:oak_planks"); // version 2
        glowing.putBoolean("glow", true);
        entries.add(glowing);
        entries.add(oldEntry(HIGH, RED, "removedmod:gone"));
        CompoundTag old = new CompoundTag();
        old.put("entries", entries);

        ChunkPaintData data = load(old);
        helper.assertValueEqual(data.get(DEEP), new PaintEntry(RED, false, Blocks.STONE), "version 1 paint");
        helper.assertValueEqual(data.get(LOW), new PaintEntry(BLUE, true, Blocks.OAK_PLANKS), "version 2 glow paint");
        helper.assertTrue(data.get(HIGH) == null, "Paint on a removed mod's block should be dropped, not fail the chunk");

        CompoundTag saved = save(data);
        helper.assertValueEqual(saved.getInt("version"), ChunkPaintData.DATA_VERSION, "saved version number");
        helper.assertFalse(saved.contains("entries"), "Saving should write the new format");
        helper.assertTrue(load(saved).view().equals(data.view()), "Paint should survive old format, new format and back");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void savedPaintListsEachPaintOnce(GameTestHelper helper) {
        ChunkPaintData data = new ChunkPaintData();
        for (int y = -64; y < -48; y++) {
            for (int x = 0; x < 16; x++) {
                data.put(new BlockPos(x, y, 3), new PaintEntry(x < 8 ? RED : BLUE, false, Blocks.STONE));
            }
        }
        CompoundTag saved = save(data);
        helper.assertValueEqual(saved.getList("palette", Tag.TAG_COMPOUND).size(), 2, "different paints saved");
        helper.assertTrue(load(saved).view().equals(data.view()), "Every block should load with its own paint");

        // A paint whose mod is gone, and a number pointing at nothing, lose only their own blocks.
        saved.getList("palette", Tag.TAG_COMPOUND).getCompound(0).putString("block", "removedmod:gone");
        int[] paints = saved.getIntArray("paints");
        paints[paints.length - 1] = 99;
        helper.assertValueEqual(load(saved).view().size(), 16 * 8 - 1, "blocks that keep their paint");
        helper.succeed();
    }

    // --- Packets ---

    private static RegistryFriendlyByteBuf buffer(GameTestHelper helper) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
    }

    private static Int2ObjectOpenHashMap<PaintEntry> toMap(PalettedPaint paint) {
        Int2ObjectOpenHashMap<PaintEntry> map = new Int2ObjectOpenHashMap<>();
        paint.forEach(map::put);
        return map;
    }

    @GameTest(template = EMPTY)
    public static void paintPacketsArriveUnchanged(GameTestHelper helper) {
        Int2ObjectOpenHashMap<PaintEntry> changes = new Int2ObjectOpenHashMap<>();
        changes.put(ChunkPaintData.pack(DEEP), new PaintEntry(RED, false, Blocks.STONE));
        changes.put(ChunkPaintData.pack(LOW), null); // scrubbed
        changes.put(ChunkPaintData.pack(HIGH), new PaintEntry(BLUE, true, Blocks.OAK_PLANKS));

        RegistryFriendlyByteBuf buf = buffer(helper);
        ChunkPos chunk = new ChunkPos(-3, 40);
        PaintChangePayload.STREAM_CODEC.encode(buf, new PaintChangePayload(chunk, PalettedPaint.of(changes)));
        PaintChangePayload arrived = PaintChangePayload.STREAM_CODEC.decode(buf);
        helper.assertValueEqual(arrived.chunkPos(), chunk, "chunk");
        helper.assertTrue(toMap(arrived.changes()).equals(changes), "Painted and scrubbed blocks should arrive as sent");
        helper.assertValueEqual(buf.readableBytes(), 0, "bytes left over");

        BlockPos world = ChunkPaintData.unpack(chunk, ChunkPaintData.pack(DEEP));
        helper.assertValueEqual(world, new BlockPos(-3 * 16 + 15, -64, 40 * 16 + 7), "world position of a packed one");
        helper.succeed();
    }

    /** Minecraft disconnects a player who is sent a packet over 1 MiB, so even a chunk painted solid must stay well below. */
    @GameTest(template = EMPTY)
    public static void fullyPaintedChunkFitsInOnePacket(GameTestHelper helper) {
        ChunkPaintData data = new ChunkPaintData();
        for (int y = -64; y < 320; y++) {
            for (int i = 0; i < 256; i++) {
                data.put(new BlockPos(i & 15, y, i >> 4), new PaintEntry((i * 7 + y) & 15, false, Blocks.STONE));
            }
        }
        RegistryFriendlyByteBuf buf = buffer(helper);
        ChunkPaintPayload.STREAM_CODEC.encode(buf, ChunkPaintPayload.of(new ChunkPos(0, 0), data));
        helper.assertTrue(buf.readableBytes() < 256 * 1024, "A fully painted chunk should be small, but was " + buf.readableBytes() + " bytes");
        helper.assertTrue(toMap(ChunkPaintPayload.STREAM_CODEC.decode(buf).paint()).equals(data.view()), "All of it should arrive");
        helper.succeed();
    }

    /** Packets are written later, on the network thread: painting on must not change one that's already on its way. */
    @GameTest(template = EMPTY)
    public static void chunkPacketIsAFixedCopy(GameTestHelper helper) {
        ChunkPaintData data = new ChunkPaintData();
        data.put(LOW, new PaintEntry(RED, false, Blocks.STONE));
        ChunkPaintPayload payload = ChunkPaintPayload.of(new ChunkPos(0, 0), data);
        data.put(LOW, new PaintEntry(BLUE, false, Blocks.STONE));
        data.put(HIGH, new PaintEntry(BLUE, false, Blocks.STONE));
        helper.assertValueEqual(payload.paint().size(), 1, "blocks in the packet");
        helper.assertValueEqual(toMap(payload.paint()).get(ChunkPaintData.pack(LOW)).color(), RED, "color in the packet");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void groupedPaintingWaitsForOneUpdate(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(1, 2, 1); // one above the other: always the same chunk
        helper.setBlock(a, Blocks.STONE);
        helper.setBlock(b, Blocks.STONE);
        var level = helper.getLevel();
        try (PaintSync.Group group = PaintSync.group(level)) {
            helper.assertTrue(PaintManager.paint(level, helper.absolutePos(a), RED), "The first block should take paint");
            helper.assertTrue(PaintManager.paint(level, helper.absolutePos(b), RED), "The second block should take paint");
            helper.assertValueEqual(group.waitingChunks(), 1, "updates waiting to be sent");
            helper.assertTrue(PaintManager.isPainted(level, helper.absolutePos(b)), "The server itself knows right away");
        }
        try (PaintSync.Group group = PaintSync.group(level)) {
            helper.assertValueEqual(group.waitingChunks(), 0, "updates left over from the last group");
        }
        helper.assertTrue(Services.PLATFORM.findPaintData(level.getChunkAt(helper.absolutePos(a))) != null, "The paint should be stored");
        helper.succeed();
    }

    // --- The client's copy ---

    private static PalettedPaint change(BlockPos pos, PaintEntry paint) {
        Int2ObjectOpenHashMap<PaintEntry> map = new Int2ObjectOpenHashMap<>();
        map.put(ChunkPaintData.pack(pos), paint);
        return PalettedPaint.of(map);
    }

    @GameTest(template = EMPTY)
    public static void paintingCopiesOnlyTheChangedSection(GameTestHelper helper) {
        PaintEntry red = new PaintEntry(RED, false, Blocks.STONE), blue = new PaintEntry(BLUE, false, Blocks.STONE);
        PaintSnapshot first = PaintSnapshot.of(change(DEEP, red)).with(change(LOW, red));
        PaintSnapshot second = first.with(change(LOW, blue)).with(change(HIGH, blue));

        helper.assertValueEqual(second.get(ChunkPaintData.pack(DEEP)), red, "untouched paint");
        helper.assertValueEqual(second.get(ChunkPaintData.pack(LOW)), blue, "repainted block");
        helper.assertValueEqual(second.get(ChunkPaintData.pack(HIGH)), blue, "paint in a new section");
        helper.assertTrue(second.get(ChunkPaintData.pack(LOW.above())) == null, "Unpainted blocks have no paint");
        helper.assertTrue(second.sharesSection(first, DEEP.getY() >> 4), "The section that didn't change should not be copied");

        // Chunk-building threads may still be reading the old one.
        helper.assertValueEqual(first.get(ChunkPaintData.pack(LOW)), red, "paint in the old snapshot");
        helper.assertTrue(first.get(ChunkPaintData.pack(HIGH)) == null, "The old snapshot must not change");

        PaintSnapshot scrubbed = second.with(change(DEEP, null)).with(change(HIGH, null));
        helper.assertValueEqual(scrubbed.get(ChunkPaintData.pack(LOW)), blue, "paint left after scrubbing the others");
        helper.assertTrue(scrubbed.get(ChunkPaintData.pack(DEEP)) == null, "Scrubbed paint should be gone");
        helper.assertTrue(scrubbed.with(change(LOW, null)) == null, "Scrubbing the last paint leaves nothing");
        helper.succeed();
    }
}
