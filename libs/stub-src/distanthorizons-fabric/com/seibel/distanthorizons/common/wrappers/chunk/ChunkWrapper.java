package com.seibel.distanthorizons.common.wrappers.chunk;

import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Compile-only stand-in for Distant Horizons' Fabric chunk wrapper (DH 3.4.0), with only the two
 * members Prolific Painting uses (fabric/compat/distanthorizons/PaintAwareChunkWrapper). The real
 * class in DH's jar uses Fabric's runtime names, so it can't be compiled against directly. Never
 * shipped; at runtime DH's own class is used. Rebuild: see libs/README.txt.
 */
public class ChunkWrapper {
    public ChunkWrapper(ChunkAccess chunk, ILevelWrapper level) {
        throw new AssertionError("compile-only stub");
    }

    /** In DH this comes from IChunkWrapper (a default method); DH compares it to skip unchanged chunks. */
    public int getBlockBiomeHashCode() {
        throw new AssertionError("compile-only stub");
    }
}
