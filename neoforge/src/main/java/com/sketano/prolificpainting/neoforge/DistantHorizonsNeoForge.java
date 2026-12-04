package com.sketano.prolificpainting.neoforge;

import com.sketano.prolificpainting.compat.distanthorizons.DhCompat;
import com.sketano.prolificpainting.compat.distanthorizons.ServerPaintIndex;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** NeoForge hooks for the Distant Horizons integration. Only loaded when DH is installed. */
final class DistantHorizonsNeoForge {
    private DistantHorizonsNeoForge() {}

    static void init() {
        DhCompat.init();
        com.sketano.prolificpainting.neoforge.compat.DistantHorizonsInternals.init();
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> DhCompat.serverTick(event.getServer()));
        // Painted chunks are copied for DH's threads while loaded; most chunks have no paint and are skipped.
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
                ServerPaintIndex.onChunkLoad(level, chunk);
            }
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) ServerPaintIndex.onChunkUnload(level, event.getChunk().getPos());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> ServerPaintIndex.clear());
    }
}
