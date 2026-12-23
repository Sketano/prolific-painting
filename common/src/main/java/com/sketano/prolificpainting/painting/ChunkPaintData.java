package com.sketano.prolificpainting.painting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sketano.prolificpainting.ProlificPainting;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;

/**
 * All paint in one chunk, saved with the chunk. Server-side and main-thread only.
 * Keys are chunk-local positions packed into one int (see {@link #pack}).
 */
public final class ChunkPaintData {
    /** Bump when the saved format changes, and keep reading the old one (see {@link #CODEC}). */
    public static final int DATA_VERSION = 4;
    // Version history:
    // 1: a list of pos, color, block
    // 2: + optional "glow" (missing = false, so version 1 data loads unchanged)
    // 3: each paint listed once, blocks point to it (see PalettedPaint.Saved)
    // 4: + optional "faces" on a paint (missing = whole block, so version 3 data loads unchanged)
    // Versions 1 and 2 never wrote their number: the codec left "version" out because it equaled its
    // default. So old saves are recognized by their shape (an "entries" list), not by a number.

    private record OldEntry(int pos, int color, boolean glow, ResourceLocation block) {
        static final Codec<OldEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("pos").forGetter(OldEntry::pos),
                Codec.INT.fieldOf("color").forGetter(OldEntry::color),
                Codec.BOOL.optionalFieldOf("glow", false).forGetter(OldEntry::glow),
                ResourceLocation.CODEC.fieldOf("block").forGetter(OldEntry::block)
        ).apply(i, OldEntry::new));
    }

    /** Versions 1 and 2. Only read, never written. */
    private static final Codec<ChunkPaintData> OLD_CODEC = OldEntry.CODEC.listOf().fieldOf("entries").codec().flatXmap(
            entries -> DataResult.success(fromOldEntries(entries)),
            data -> DataResult.error(() -> "The old chunk paint format is only read, never written"));

    private static final Codec<ChunkPaintData> CURRENT_CODEC = PalettedPaint.Saved.CODEC.xmap(
            ChunkPaintData::fromSaved, data -> PalettedPaint.of(data.entries).toSaved(DATA_VERSION));

    /** Writes the current format, reads all of them. */
    public static final Codec<ChunkPaintData> CODEC = Codec.withAlternative(CURRENT_CODEC, OLD_CODEC);

    private final Int2ObjectOpenHashMap<PaintEntry> entries = new Int2ObjectOpenHashMap<>();

    /** x and z are 0-15 (4 bits each), y keeps its sign in the remaining bits. */
    public static int pack(BlockPos pos) {
        return pack(pos.getX(), pos.getY(), pos.getZ());
    }

    public static int pack(int x, int y, int z) {
        return (y << 8) | ((z & 15) << 4) | (x & 15);
    }

    /** The world position of a packed one. */
    public static BlockPos unpack(ChunkPos chunk, int packed) {
        return chunk.getBlockAt(localX(packed), y(packed), localZ(packed));
    }

    public static int localX(int packed) { return packed & 15; }
    public static int localZ(int packed) { return (packed >> 4) & 15; }
    public static int y(int packed) { return packed >> 8; }

    public PaintEntry get(BlockPos pos) {
        return entries.get(pack(pos));
    }

    public void put(BlockPos pos, PaintEntry entry) {
        entries.put(pack(pos), entry);
    }

    /** @return true if something was removed */
    public boolean remove(BlockPos pos) {
        return entries.remove(pack(pos)) != null;
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public Int2ObjectMap<PaintEntry> view() {
        return it.unimi.dsi.fastutil.ints.Int2ObjectMaps.unmodifiable(entries);
    }

    private static ChunkPaintData fromSaved(PalettedPaint.Saved saved) {
        ChunkPaintData data = new ChunkPaintData();
        if (saved.version() > DATA_VERSION) {
            ProlificPainting.LOGGER.warn("Chunk paint was saved by a newer Prolific Painting (format {}); loading what we understand.", saved.version());
        }
        saved.forEach((packed, paint) -> data.entries.put(packed, paint));
        return data;
    }

    private static ChunkPaintData fromOldEntries(List<OldEntry> entries) {
        ChunkPaintData data = new ChunkPaintData();
        int dropped = 0;
        for (OldEntry e : entries) {
            // If the painted block's mod was removed, drop that paint instead of failing the whole chunk.
            Block block = BuiltInRegistries.BLOCK.getOptional(e.block()).orElse(null);
            if (block == null) {
                dropped++;
                continue;
            }
            data.entries.put(e.pos(), new PaintEntry(e.color() & 0xFFFFFF, e.glow(), block));
        }
        if (dropped > 0) {
            ProlificPainting.LOGGER.warn("Dropped paint on {} block(s) whose block no longer exists.", dropped);
        }
        return data;
    }
}
