package com.sketano.prolificpainting.painting;

import com.sketano.prolificpainting.network.PaintChangePayload;
import com.sketano.prolificpainting.platform.Services;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/**
 * Tells players about paint changes. A tool that paints many blocks at once opens a {@link #group},
 * so players get one update per chunk instead of one per block. Server thread only.
 */
public final class PaintSync {
    @Nullable
    private static Group open;

    private PaintSync() {}

    /**
     * Holds back updates in this level until closed (use try-with-resources). Groups can be nested:
     * only the outermost one sends.
     */
    public static Group group(ServerLevel level) {
        Group group = new Group(level);
        if (open == null) open = group;
        return group;
    }

    /** @param entry the new paint, or null if it was removed */
    static void changed(ServerLevel level, BlockPos pos, @Nullable PaintEntry entry) {
        int packed = ChunkPaintData.pack(pos);
        if (open != null && open.level == level) {
            open.changes.computeIfAbsent(ChunkPos.asLong(pos), k -> new Int2ObjectOpenHashMap<>()).put(packed, entry);
        } else {
            send(level, new ChunkPos(pos), Int2ObjectMaps.singleton(packed, entry));
        }
    }

    private static void send(ServerLevel level, ChunkPos chunk, Int2ObjectMap<PaintEntry> changes) {
        Services.PLATFORM.sendToPlayersTrackingChunk(level, chunk, new PaintChangePayload(chunk, PalettedPaint.of(changes)));
    }

    public static final class Group implements AutoCloseable {
        private final ServerLevel level;
        /** chunk → packed position → new paint (null = removed). A block changed twice sends its last state. */
        private final Long2ObjectOpenHashMap<Int2ObjectOpenHashMap<PaintEntry>> changes = new Long2ObjectOpenHashMap<>();

        private Group(ServerLevel level) {
            this.level = level;
        }

        /** How many chunks have changes waiting. For tests. */
        public int waitingChunks() {
            return changes.size();
        }

        @Override
        public void close() {
            if (open != this) return; // nested: the outer group sends
            open = null;
            for (Long2ObjectMap.Entry<Int2ObjectOpenHashMap<PaintEntry>> e : changes.long2ObjectEntrySet()) {
                send(level, new ChunkPos(e.getLongKey()), e.getValue());
            }
        }
    }
}
