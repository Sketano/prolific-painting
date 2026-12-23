package com.sketano.prolificpainting.fabric.compat.distanthorizons;

import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.compat.distanthorizons.DhCompat;
import com.sketano.prolificpainting.compat.distanthorizons.ServerPaintIndex;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * Fabric hooks for the Distant Horizons integration, the same as NeoForge's DistantHorizonsNeoForge.
 * What they do is in shared compat/distanthorizons. Only loaded when DH is installed.
 */
public final class DistantHorizonsFabric {
    private DistantHorizonsFabric() {}

    public static void init() {
        DhCompat.init();
        useChunkWrapper();
        ServerTickEvents.END_SERVER_TICK.register(DhCompat::serverTick);
        // Painted chunks are copied for DH's threads while loaded; most chunks have no paint and are skipped.
        ServerChunkEvents.CHUNK_LOAD.register(ServerPaintIndex::onChunkLoad);
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> ServerPaintIndex.onChunkUnload(level, chunk.getPos()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DhCompat.serverStopped());
    }

    /** Hands DH our paint-aware chunk wrapper, if DH's internals are still as we expect. */
    private static void useChunkWrapper() {
        try {
            // Touch the DH internals we rely on now, so a changed DH is caught here, not mid-game.
            Class.forName("com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper")
                    .getConstructor(net.minecraft.world.level.chunk.ChunkAccess.class, ILevelWrapper.class);
            DhCompat.chunkArgs = (chunk, level, dhLevel, request) -> new Object[]{new PaintAwareChunkWrapper(chunk, (ILevelWrapper) dhLevel, request)};
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            ProlificPainting.LOGGER.warn("This Distant Horizons version changed internals Prolific Painting uses; "
                    + "distant paint will only update when DH rebuilds a chunk for other reasons.", e);
        }
    }
}
