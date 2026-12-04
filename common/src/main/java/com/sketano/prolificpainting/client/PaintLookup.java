package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.painting.PaintEntry;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.jetbrains.annotations.Nullable;

/**
 * Paint for a block being drawn, for the world it's drawn in. The normal world (and its chunk
 * builders' views of it) use the client paint cache. Other render worlds, like a Create
 * contraption's, have local coordinates: looking those up in the world's paint would paint the
 * wrong blocks, so they implement {@link PaintedRenderLevel} and bring their own (or none).
 * Called from chunk-building threads: only reads.
 */
public final class PaintLookup {
    private PaintLookup() {}

    /** A render world that isn't the real world. */
    public interface PaintedRenderLevel {
        /** Paint by this world's own coordinates, or null for "no paint here". */
        @Nullable
        Function<BlockPos, PaintEntry> prolificpainting$paint();
    }

    /**
     * A view that only wraps another world (Create draws contraptions through one). Paint comes from
     * the world it wraps.
     */
    public interface WrappingLevel {
        BlockAndTintGetter prolificpainting$wrapped();
    }

    /** Wrappers can wrap wrappers; this many is plenty and guards against a loop. */
    private static final int MAX_UNWRAP = 8;

    @Nullable
    public static PaintEntry get(BlockAndTintGetter level, BlockPos pos) {
        for (int i = 0; i < MAX_UNWRAP && level instanceof WrappingLevel wrapper; i++) {
            level = wrapper.prolificpainting$wrapped();
        }
        if (level instanceof PaintedRenderLevel render) {
            Function<BlockPos, PaintEntry> paint = render.prolificpainting$paint();
            return paint == null ? null : paint.apply(pos);
        }
        return ClientPaintCache.get(pos);
    }
}
