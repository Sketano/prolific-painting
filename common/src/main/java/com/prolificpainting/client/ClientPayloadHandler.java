package com.prolificpainting.client;

import com.prolificpainting.network.ChunkPaintPayload;
import com.prolificpainting.network.PaintChangePayload;
import com.prolificpainting.painting.PaintEntry;

/** Applies paint packets on the client. Must be called on the main client thread. */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {}

    /** Told after paint changes (Flywheel rebuilds painted machine parts). Set by optional integrations. */
    public static volatile java.util.function.Consumer<net.minecraft.core.BlockPos> paintChanged = pos -> {};
    public static volatile java.util.function.Consumer<net.minecraft.world.level.ChunkPos> chunkPaintChanged = pos -> {};

    public static void handleChunk(ChunkPaintPayload payload) {
        ClientPaintCache.setChunk(payload.chunkPos(), payload.entries());
        chunkPaintChanged.accept(payload.chunkPos());
    }

    public static void handleFallingPaint(com.prolificpainting.network.FallingPaintPayload payload) {
        ClientFallingPaint.handle(payload);
    }

    public static void handleHeldTool(com.prolificpainting.network.HeldToolStatePayload payload) {
        HeldToolClient.setHolding(payload.entityId(), payload.active());
    }

    public static void handleSplotches(com.prolificpainting.network.EntitySplotchesPayload payload) {
        com.prolificpainting.splotch.client.ClientSplotches.set(payload.entityId(), payload.splotches());
    }

    public static void handleChange(PaintChangePayload payload) {
        ClientPaintCache.applyChange(payload.pos(),
                payload.painted() ? new PaintEntry(payload.color(), payload.glow(), payload.block()) : null);
        paintChanged.accept(payload.pos());
    }
}
