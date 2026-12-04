package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintEntry;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/**
 * The client's copy of paint in loaded chunks.
 *
 * Written only on the main client thread, but read by chunk-meshing worker threads (every block
 * model asks "am I painted?" while its chunk is built). So it is copy-on-write: every change builds
 * new maps and swaps one volatile reference. Readers never lock, never see a half-made change, and
 * never allocate (primitive keys, no boxing), which matters because this runs for every block.
 */
public final class ClientPaintCache {
    /** chunk pos (long) → chunk-local packed pos → paint. Both levels are never modified after publishing. */
    private static volatile Long2ObjectOpenHashMap<Int2ObjectOpenHashMap<PaintEntry>> chunks = new Long2ObjectOpenHashMap<>();

    private ClientPaintCache() {}

    /** Paint at this position, or null. Safe from any thread. */
    @Nullable
    public static PaintEntry get(BlockPos pos) {
        Int2ObjectOpenHashMap<PaintEntry> chunk = chunks.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        return chunk == null ? null : chunk.get(ChunkPaintData.pack(pos));
    }

    /** All paint in one chunk (key = {@link ChunkPos#toLong}), or null. Never modified; safe from any thread. */
    @Nullable
    public static Int2ObjectMap<PaintEntry> chunk(long chunkKey) {
        return chunks.get(chunkKey);
    }

    /**
     * Told when the client's paint for a chunk changes (main thread). Used by optional integrations
     * such as Distant Horizons; does nothing unless one is installed.
     */
    public static volatile java.util.function.LongConsumer chunkChanged = key -> {};

    /** Whether the client has paint recorded for this block (used to predict clicks). */
    public static boolean isPainted(BlockPos pos) {
        return get(pos) != null;
    }

    // --- Main thread only below ---

    public static void setChunk(ChunkPos pos, Int2ObjectMap<PaintEntry> entries) {
        IntSet dirtySections = new IntOpenHashSet();
        Long2ObjectOpenHashMap<Int2ObjectOpenHashMap<PaintEntry>> next = new Long2ObjectOpenHashMap<>(chunks);
        Int2ObjectOpenHashMap<PaintEntry> old = next.get(pos.toLong());
        if (old != null) collectSections(old, dirtySections);
        if (entries.isEmpty()) {
            next.remove(pos.toLong());
        } else {
            Int2ObjectOpenHashMap<PaintEntry> copy = new Int2ObjectOpenHashMap<>(entries);
            next.put(pos.toLong(), copy);
            collectSections(copy, dirtySections);
        }
        chunks = next;
        for (int sectionY : dirtySections) markDirty(pos.x, sectionY, pos.z);
        chunkChanged.accept(pos.toLong());
    }

    /** @param entry null = paint removed */
    public static void applyChange(BlockPos pos, @Nullable PaintEntry entry) {
        long key = ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
        Long2ObjectOpenHashMap<Int2ObjectOpenHashMap<PaintEntry>> next = new Long2ObjectOpenHashMap<>(chunks);
        Int2ObjectOpenHashMap<PaintEntry> old = next.get(key);
        Int2ObjectOpenHashMap<PaintEntry> chunk = old == null ? new Int2ObjectOpenHashMap<>() : new Int2ObjectOpenHashMap<>(old);
        if (entry != null) {
            chunk.put(ChunkPaintData.pack(pos), entry);
        } else {
            chunk.remove(ChunkPaintData.pack(pos));
        }
        if (chunk.isEmpty()) next.remove(key); else next.put(key, chunk);
        chunks = next;
        chunkChanged.accept(key);
        markDirty(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getY()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    /** Chunk left the client's view. No redraw needed: its mesh is gone too. */
    public static void removeChunk(ChunkPos pos) {
        if (!chunks.containsKey(pos.toLong())) return;
        Long2ObjectOpenHashMap<Int2ObjectOpenHashMap<PaintEntry>> next = new Long2ObjectOpenHashMap<>(chunks);
        next.remove(pos.toLong());
        chunks = next;
    }

    public static void clear() {
        chunks = new Long2ObjectOpenHashMap<>();
    }

    private static void collectSections(Int2ObjectOpenHashMap<PaintEntry> chunk, IntSet out) {
        for (int packed : chunk.keySet()) out.add(SectionPos.blockToSectionCoord(ChunkPaintData.y(packed)));
    }

    private static void markDirty(int sectionX, int sectionY, int sectionZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer != null) mc.levelRenderer.setSectionDirty(sectionX, sectionY, sectionZ);
    }
}
