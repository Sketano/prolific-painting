package com.sketano.prolificpainting.compat.distanthorizons;

import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.platform.Services;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * Read-only copies of the server's paint, for DH's worker threads. The real paint lives in chunk
 * data that only the server thread may touch, so painted chunks are copied here when they load and
 * again (batched) after their paint changes. Only painted, loaded chunks are kept, and only while DH
 * is installed.
 */
public final class ServerPaintIndex {
    /** dimension → chunk key → copy of that chunk's paint (never modified after it's put here) */
    private static final Map<ResourceKey<Level>, Map<Long, Int2ObjectMap<PaintEntry>>> COPIES = new ConcurrentHashMap<>();
    /** Server thread only. */
    private static final Map<ResourceKey<Level>, LongSet> DIRTY = new HashMap<>();

    private ServerPaintIndex() {}

    /** Any thread. */
    @Nullable
    public static Int2ObjectMap<PaintEntry> get(ResourceKey<Level> dimension, long chunkKey) {
        Map<Long, Int2ObjectMap<PaintEntry>> level = COPIES.get(dimension);
        return level == null ? null : level.get(chunkKey);
    }

    // --- Server thread only below ---

    public static void onChunkLoad(ServerLevel level, LevelChunk chunk) {
        if (Services.PLATFORM.hasPaintData(chunk)) refresh(level, chunk);
    }

    public static void onChunkUnload(ServerLevel level, ChunkPos pos) {
        Map<Long, Int2ObjectMap<PaintEntry>> copies = COPIES.get(level.dimension());
        if (copies != null) copies.remove(pos.toLong());
    }

    public static void markDirty(ServerLevel level, ChunkPos pos) {
        DIRTY.computeIfAbsent(level.dimension(), k -> new LongOpenHashSet()).add(pos.toLong());
    }

    /** Chunks whose paint changed since the last call. */
    public static LongSet takeDirty(ServerLevel level) {
        LongSet dirty = DIRTY.remove(level.dimension());
        return dirty == null ? LongSet.of() : dirty;
    }

    public static void refresh(ServerLevel level, LevelChunk chunk) {
        Map<Long, Int2ObjectMap<PaintEntry>> copies = COPIES.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        ChunkPaintData data = Services.PLATFORM.hasPaintData(chunk) ? Services.PLATFORM.getPaintData(chunk) : null;
        if (data == null || data.isEmpty()) {
            copies.remove(chunk.getPos().toLong());
        } else {
            copies.put(chunk.getPos().toLong(), new Int2ObjectOpenHashMap<>(data.view()));
        }
    }

    public static void clear() {
        COPIES.clear();
        DIRTY.clear();
    }
}
