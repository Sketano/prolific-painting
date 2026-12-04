package com.sketano.prolificpainting.fabric.compat.distanthorizons;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * DH's own Fabric chunk wrapper, marked as changed for DH's "did this chunk change?" check. Same
 * trick, for the same reason, as NeoForge's neoforge/compat/PaintAwareChunkWrapper (read that one
 * for the full story): DH skips a chunk whose block and biome hash didn't change, and painting
 * doesn't change blocks, so each paint update gets a fresh stamp mixed into that hash.
 * DH internals, not its API: checked against DH 3.4.0. {@link DistantHorizonsFabric} notices if a
 * future DH changes it and falls back to plain updates.
 */
final class PaintAwareChunkWrapper extends ChunkWrapper {
    /** Same for both hash checks DH makes on this request (queueing, then storing). */
    private final int stamp = java.util.concurrent.ThreadLocalRandom.current().nextInt() | 1;

    PaintAwareChunkWrapper(ChunkAccess chunk, ILevelWrapper level) {
        super(chunk, level);
    }

    @Override
    public int getBlockBiomeHashCode() {
        return super.getBlockBiomeHashCode() ^ stamp;
    }
}
