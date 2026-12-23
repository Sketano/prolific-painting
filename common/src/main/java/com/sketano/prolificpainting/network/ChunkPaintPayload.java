package com.sketano.prolificpainting.network;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PalettedPaint;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.ChunkPos;

/**
 * Server → client: all paint in a chunk. Sent once when the player receives the chunk,
 * and only if the chunk has any paint.
 */
public record ChunkPaintPayload(ChunkPos chunkPos, PalettedPaint paint) implements CustomPacketPayload {
    public static final Type<ChunkPaintPayload> TYPE = new Type<>(ProlificPainting.id("chunk_paint_v" + PaintNetwork.VERSION));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChunkPaintPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeChunkPos(payload.chunkPos);
                PalettedPaint.STREAM_CODEC.encode(buf, payload.paint);
            },
            buf -> new ChunkPaintPayload(buf.readChunkPos(), PalettedPaint.STREAM_CODEC.decode(buf)));

    /** Copies the paint, so it can be written later on the network thread. Call on the server thread. */
    public static ChunkPaintPayload of(ChunkPos pos, ChunkPaintData data) {
        return new ChunkPaintPayload(pos, PalettedPaint.of(data.view()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
