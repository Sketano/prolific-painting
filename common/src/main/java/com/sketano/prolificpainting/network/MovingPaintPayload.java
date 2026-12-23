package com.sketano.prolificpainting.network;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.Coat;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → client: a piston started moving painted blocks. Sent once per move, just before vanilla
 * tells the client about the move itself, and only if any of the blocks is painted.
 */
public record MovingPaintPayload(List<Moved> blocks) implements CustomPacketPayload {
    /** A painted block on the move. @param to where it will land */
    public record Moved(BlockPos to, Coat paint) {
        static final StreamCodec<ByteBuf, Moved> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Moved::to,
                Coat.STREAM_CODEC, Moved::paint,
                Moved::new);
    }

    public static final Type<MovingPaintPayload> TYPE = new Type<>(ProlificPainting.id("moving_paint"));
    public static final StreamCodec<ByteBuf, MovingPaintPayload> STREAM_CODEC =
            Moved.STREAM_CODEC.apply(ByteBufCodecs.list()).map(MovingPaintPayload::new, MovingPaintPayload::blocks);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
