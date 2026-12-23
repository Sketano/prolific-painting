package com.sketano.prolificpainting.fabric.compat.distanthorizons;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import com.sketano.prolificpainting.compat.distanthorizons.RebuildRequests;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * DH's own Fabric chunk wrapper, marked as changed for DH's "did this chunk change?" check. Same
 * trick, for the same reason, as NeoForge's neoforge/compat/PaintAwareChunkWrapper (read that one
 * for the full story): DH skips a chunk whose block and biome hash didn't change, and painting
 * doesn't change blocks, so each paint update gets a fresh stamp mixed into that hash.
 * DH internals, not its API: checked against DH 3.4.1. {@link DistantHorizonsFabric} notices if a
 * future DH changes it and falls back to plain updates.
 */
final class PaintAwareChunkWrapper extends ChunkWrapper {
    /** Holds the stamp, and learns here that DH accepted the request (DH only asks accepted chunks for their hash). */
    private final RebuildRequests.Request request;

    PaintAwareChunkWrapper(ChunkAccess chunk, ILevelWrapper level, RebuildRequests.Request request) {
        super(chunk, level);
        this.request = request;
    }

    @Override
    public int getBlockBiomeHashCode() {
        return request.mark(super.getBlockBiomeHashCode());
    }
}
