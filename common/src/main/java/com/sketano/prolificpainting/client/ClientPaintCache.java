package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintSnapshot;
import com.sketano.prolificpainting.painting.PalettedPaint;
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
 * a new map (copying only the 16×16×16 sections that changed) and swaps one volatile reference.
 * Readers never lock, never see a half-made change, and never allocate (primitive keys, no boxing),
 * which matters because this runs for every block.
 */
public final class ClientPaintCache {
    /** chunk pos (long) → that chunk's paint. Never modified after publishing. */
    private static volatile Long2ObjectOpenHashMap<PaintSnapshot> chunks = new Long2ObjectOpenHashMap<>();

    private ClientPaintCache() {}

    /** Paint at this position, or null. Safe from any thread. */
    @Nullable
    public static PaintEntry get(BlockPos pos) {
        PaintSnapshot chunk = chunks.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        return chunk == null ? null : chunk.get(ChunkPaintData.pack(pos));
    }

    /** All paint in one chunk (key = {@link ChunkPos#toLong}), or null. Never modified; safe from any thread. */
    @Nullable
    public static PaintSnapshot chunk(long chunkKey) {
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

    /** All paint of a chunk that just arrived. */
    public static void setChunk(ChunkPos pos, PalettedPaint paint) {
        IntSet dirtySections = new IntOpenHashSet();
        PaintSnapshot old = chunks.get(pos.toLong());
        PaintSnapshot next = PaintSnapshot.of(paint);
        if (old != null) old.forEachSection(dirtySections::add);
        if (next != null) next.forEachSection(dirtySections::add);
        publish(pos, next, dirtySections);
    }

    /** Some blocks of a chunk were painted or scrubbed. */
    public static void applyChanges(ChunkPos pos, PalettedPaint changes) {
        IntSet dirtySections = new IntOpenHashSet();
        changes.forEach((packed, paint) -> dirtySections.add(SectionPos.blockToSectionCoord(ChunkPaintData.y(packed))));
        PaintSnapshot old = chunks.get(pos.toLong());
        publish(pos, old == null ? PaintSnapshot.of(changes) : old.with(changes), dirtySections);
    }

    /** @param paint null = the chunk has no paint left */
    private static void publish(ChunkPos pos, @Nullable PaintSnapshot paint, IntSet dirtySections) {
        Long2ObjectOpenHashMap<PaintSnapshot> next = new Long2ObjectOpenHashMap<>(chunks);
        if (paint == null) next.remove(pos.toLong()); else next.put(pos.toLong(), paint);
        chunks = next;
        for (int sectionY : dirtySections) markDirty(pos.x, sectionY, pos.z);
        chunkChanged.accept(pos.toLong());
    }

    /** Chunk left the client's view. No redraw needed: its mesh is gone too. */
    public static void removeChunk(ChunkPos pos) {
        if (!chunks.containsKey(pos.toLong())) return;
        Long2ObjectOpenHashMap<PaintSnapshot> next = new Long2ObjectOpenHashMap<>(chunks);
        next.remove(pos.toLong());
        chunks = next;
    }

    public static void clear() {
        chunks = new Long2ObjectOpenHashMap<>();
    }

    private static void markDirty(int sectionX, int sectionY, int sectionZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer != null) mc.levelRenderer.setSectionDirty(sectionX, sectionY, sectionZ);
    }
}
