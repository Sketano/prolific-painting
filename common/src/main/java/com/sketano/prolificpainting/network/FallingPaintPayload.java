package com.sketano.prolificpainting.network;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.Coat;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → client: a falling block entity carries paint (sent once, when the player starts seeing it). */
public record FallingPaintPayload(int entityId, Coat paint) implements CustomPacketPayload {
    public static final Type<FallingPaintPayload> TYPE = new Type<>(ProlificPainting.id("falling_paint_v" + PaintNetwork.VERSION));
    public static final StreamCodec<ByteBuf, FallingPaintPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FallingPaintPayload::entityId,
            Coat.STREAM_CODEC, FallingPaintPayload::paint,
            FallingPaintPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
