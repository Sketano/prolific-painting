package com.sketano.prolificpainting.neoforge.compat;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.compat.distanthorizons.DhCompat;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;

/** Plugs {@link PaintAwareChunkWrapper} into {@link DhCompat}. Only loaded when DH is installed. */
public final class DistantHorizonsInternals {
    private DistantHorizonsInternals() {}

    public static void init() {
        try {
            // Touch the DH internals we rely on now, so a changed DH is caught here, not mid-game.
            Class.forName("com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge")
                    .getConstructor(net.minecraft.world.level.chunk.ChunkAccess.class, ILevelWrapper.class);
            DhCompat.chunkArgs = (chunk, level, dhLevel, request) -> new Object[]{new PaintAwareChunkWrapper(chunk, (ILevelWrapper) dhLevel, request)};
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            ProlificPainting.LOGGER.warn("This Distant Horizons version changed internals Prolific Painting uses; "
                    + "distant paint will only update when DH rebuilds a chunk for other reasons.", e);
        }
    }
}
