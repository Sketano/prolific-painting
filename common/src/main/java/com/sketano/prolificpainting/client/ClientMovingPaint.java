package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.network.MovingPaintPayload;
import com.sketano.prolificpainting.painting.Coat;
import com.sketano.prolificpainting.painting.PaintEntry;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Paint of blocks a piston is moving right now, so they're drawn painted on the way (Sketano, Dec 23:
 * pushed blocks went bare until they landed). While a block moves, its spot holds vanilla's "moving
 * piston" stand-in, which never has paint of its own (see PaintFamilies). Render thread only.
 */
public final class ClientMovingPaint {
    private ClientMovingPaint() {}

    /**
     * How long paint is kept, in client ticks. A push takes 2; vanilla keeps drawing the moving block
     * up to 5 more while it waits for the server, and the rest covers lag.
     */
    private static final int KEEP_TICKS = 20;

    private static final class Moving {
        final Coat paint;
        int ticksLeft = KEEP_TICKS;
        /** The moving block this paint is for, so an unpainted block pushed to the same spot right after doesn't wear it. */
        @Nullable
        PistonMovingBlockEntity block;

        Moving(Coat paint) {
            this.paint = paint;
        }
    }

    /** By the spot each block will land on. */
    private static final Long2ObjectMap<Moving> MOVING = new Long2ObjectOpenHashMap<>();
    /** The paint of the moving block being drawn, or null. */
    @Nullable
    private static PaintEntry drawing;

    public static void handle(MovingPaintPayload payload) {
        for (MovingPaintPayload.Moved moved : payload.blocks()) MOVING.put(moved.to().asLong(), new Moving(moved.paint()));
    }

    /** Vanilla starts drawing a moving block. */
    public static void startDrawing(PistonMovingBlockEntity block) {
        drawing = MOVING.isEmpty() ? null : find(block);
    }

    public static void stopDrawing() {
        drawing = null;
    }

    /** The paint for the moving block being drawn, or null for none. */
    @Nullable
    public static PaintEntry drawing() {
        return drawing;
    }

    @Nullable
    private static PaintEntry find(PistonMovingBlockEntity block) {
        Moving moving = MOVING.get(block.getBlockPos().asLong());
        if (moving == null) return null;
        // One that has arrived already is left over from the move before this one.
        if (moving.block == null && block.getProgress(0) < 1) moving.block = block;
        return moving.block == block ? moving.paint.on(block.getMovedState().getBlock()) : null;
    }

    public static void tick() {
        if (!MOVING.isEmpty()) MOVING.values().removeIf(moving -> --moving.ticksLeft <= 0);
    }

    public static void clear() {
        MOVING.clear();
    }
}
