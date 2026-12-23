package com.sketano.prolificpainting.compat.distanthorizons;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.ClientPaintCache;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Client half of the DH integration, for servers without DH (then each client builds its own LODs
 * from the chunks it receives). Only loaded on clients with DH installed.
 *
 * <p>Paint arrives right after its chunk, so a chunk DH already converted is handed back to DH once
 * its paint is known, and again whenever it changes. In single player and on servers with DH, the
 * server side does this instead and DH skips client updates by itself.
 */
public final class DhClientCompat {
    private static final LongOpenHashSet DIRTY = new LongOpenHashSet();
    private static final RebuildRequests REQUESTS = new RebuildRequests();
    private static int ticks;

    private DhClientCompat() {}

    public static void init() {
        DhCompat.clientPaint = ClientPaintCache::chunk;
        ClientPaintCache.chunkChanged = DIRTY::add;
    }

    /** Client tick. */
    public static void tick() {
        if (++ticks < PaintSettings.dhUpdateTicks) return;
        ticks = 0;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        // Single player: the integrated server's DH builds the LODs (see DhCompat.serverTick).
        if (level == null || mc.hasSingleplayerServer() || !PaintSettings.distantHorizonsPaint) {
            clear();
            return;
        }
        Long2IntMap due = REQUESTS.due(level.dimension(), DIRTY);
        DIRTY.clear();
        if (due.isEmpty()) return;
        IDhApiLevelWrapper dhLevel = DhCompat.findLevel(level);
        if (dhLevel == null) return;
        for (Long2IntMap.Entry e : due.long2IntEntrySet()) {
            long key = e.getLongKey();
            LevelChunk chunk = level.getChunkSource().getChunk(ChunkPos.getX(key), ChunkPos.getZ(key), false);
            if (chunk != null) DhCompat.rebuild(dhLevel, chunk, level, REQUESTS.send(level.dimension(), key, e.getIntValue()));
        }
    }

    public static void clear() {
        DIRTY.clear();
        REQUESTS.clear();
    }
}
