package com.sketano.prolificpainting.network;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.PalettedPaint;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.ChunkPos;

/**
 * Server → client: blocks in one chunk were painted or scrubbed, all by the same action (one block
 * for a brush, a whole patch for a roller). Only sent when something changes.
 */
public record PaintChangePayload(ChunkPos chunkPos, PalettedPaint changes) implements CustomPacketPayload {
    public static final Type<PaintChangePayload> TYPE = new Type<>(ProlificPainting.id("paint_change_v" + PaintNetwork.VERSION));

    public static final StreamCodec<RegistryFriendlyByteBuf, PaintChangePayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeChunkPos(payload.chunkPos);
                PalettedPaint.STREAM_CODEC.encode(buf, payload.changes);
            },
            buf -> new PaintChangePayload(buf.readChunkPos(), PalettedPaint.STREAM_CODEC.decode(buf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
