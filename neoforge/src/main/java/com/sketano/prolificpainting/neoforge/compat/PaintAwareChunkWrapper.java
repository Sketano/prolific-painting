package com.sketano.prolificpainting.neoforge.compat;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import com.sketano.prolificpainting.compat.distanthorizons.RebuildRequests;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * DH's own chunk wrapper, marked as changed for DH's "did this chunk change?" check.
 *
 * <p>Before rebuilding a chunk, DH compares a hash of its blocks and biomes with the last one it
 * stored, and skips the chunk if they match. Painting doesn't change blocks, so without this DH
 * would ignore every paint update. We only ask for a rebuild when paint really changed, so each
 * request gets a fresh stamp mixed into the hash; DH then rebuilds it like an edited chunk. (A hash
 * of the paint itself isn't enough: scrubbing everything would give back DH's old hash.)
 * DH's {@code overwriteChunkDataAsync} accepts a ready-made wrapper, so we hand it this one; nothing
 * else in DH is changed. The next time DH loads the chunk normally it rebuilds it once more, as it
 * does for any chunk edited since.
 *
 * <p>This is DH internals, not its API (there is no API way around the check). If a future DH
 * changes it, {@link DistantHorizonsInternals} notices and falls back to plain updates.
 */
final class PaintAwareChunkWrapper extends ChunkWrapper_neoforge {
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
