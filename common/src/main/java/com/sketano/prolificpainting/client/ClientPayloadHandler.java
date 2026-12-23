package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.network.ChunkPaintPayload;
import com.sketano.prolificpainting.network.PaintChangePayload;
import com.sketano.prolificpainting.painting.ChunkPaintData;

/** Applies paint packets on the client. Must be called on the main client thread. */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {}

    /** Told after paint changes (Flywheel rebuilds painted machine parts). Set by optional integrations. */
    public static volatile java.util.function.Consumer<net.minecraft.core.BlockPos> paintChanged = pos -> {};
    public static volatile java.util.function.Consumer<net.minecraft.world.level.ChunkPos> chunkPaintChanged = pos -> {};

    public static void handleChunk(ChunkPaintPayload payload) {
        ClientPaintCache.setChunk(payload.chunkPos(), payload.paint());
        chunkPaintChanged.accept(payload.chunkPos());
    }

    public static void handleFallingPaint(com.sketano.prolificpainting.network.FallingPaintPayload payload) {
        ClientFallingPaint.handle(payload);
    }

    public static void handleMovingPaint(com.sketano.prolificpainting.network.MovingPaintPayload payload) {
        ClientMovingPaint.handle(payload);
    }

    public static void handleHeldTool(com.sketano.prolificpainting.network.HeldToolStatePayload payload) {
        HeldToolClient.setHolding(payload.entityId(), payload.active());
    }

    public static void handleSplotches(com.sketano.prolificpainting.network.EntitySplotchesPayload payload) {
        com.sketano.prolificpainting.splotch.client.ClientSplotches.set(payload.entityId(), payload.splotches());
    }

    public static void handleChange(PaintChangePayload payload) {
        ClientPaintCache.applyChanges(payload.chunkPos(), payload.changes());
        payload.changes().forEach((packed, paint) -> paintChanged.accept(ChunkPaintData.unpack(payload.chunkPos(), packed)));
    }
}
