package com.sketano.prolificpainting.painting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sketano.prolificpainting.ProlificPainting;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/**
 * All paint in one chunk, saved with the chunk. Server-side and main-thread only.
 * Keys are chunk-local positions packed into one int (see {@link #pack}).
 */
public final class ChunkPaintData {
    /** Bump when the saved format changes, and add a migration in {@link #fromSaved}. */
    public static final int DATA_VERSION = 2;
    // Version history:
    // 1: pos, color, block
    // 2: + optional "glow" (missing = false, so version 1 data loads unchanged)

    private record SavedEntry(int pos, int color, boolean glow, ResourceLocation block) {
        static final Codec<SavedEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("pos").forGetter(SavedEntry::pos),
                Codec.INT.fieldOf("color").forGetter(SavedEntry::color),
                Codec.BOOL.optionalFieldOf("glow", false).forGetter(SavedEntry::glow),
                ResourceLocation.CODEC.fieldOf("block").forGetter(SavedEntry::block)
        ).apply(i, SavedEntry::new));
    }

    private record Saved(int version, List<SavedEntry> entries) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("version", DATA_VERSION).forGetter(Saved::version),
                SavedEntry.CODEC.listOf().fieldOf("entries").forGetter(Saved::entries)
        ).apply(i, Saved::new));
    }

    public static final Codec<ChunkPaintData> CODEC = Saved.CODEC.xmap(ChunkPaintData::fromSaved, ChunkPaintData::toSaved);

    private final Int2ObjectOpenHashMap<PaintEntry> entries = new Int2ObjectOpenHashMap<>();

    /** x and z are 0-15 (4 bits each), y keeps its sign in the remaining bits. */
    public static int pack(BlockPos pos) {
        return pack(pos.getX(), pos.getY(), pos.getZ());
    }

    public static int pack(int x, int y, int z) {
        return (y << 8) | ((z & 15) << 4) | (x & 15);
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

    private static ChunkPaintData fromSaved(Saved saved) {
        ChunkPaintData data = new ChunkPaintData();
        if (saved.version() > DATA_VERSION) {
            ProlificPainting.LOGGER.warn("Chunk paint was saved by a newer Prolific Painting (format {}); loading what we understand.", saved.version());
        }
        int dropped = 0;
        for (SavedEntry e : saved.entries()) {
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

    private Saved toSaved() {
        List<SavedEntry> list = new ArrayList<>(entries.size());
        for (Int2ObjectMap.Entry<PaintEntry> e : entries.int2ObjectEntrySet()) {
            list.add(new SavedEntry(e.getIntKey(), e.getValue().color(), e.getValue().glow(), BuiltInRegistries.BLOCK.getKey(e.getValue().block())));
        }
        return new Saved(DATA_VERSION, list);
    }
}
