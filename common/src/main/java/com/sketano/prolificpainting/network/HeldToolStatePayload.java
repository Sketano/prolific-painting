package com.sketano.prolificpainting.network;

import com.sketano.prolificpainting.ProlificPainting;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → nearby clients: a player started or stopped holding a paint tool (for animations). Sent only on change. */
public record HeldToolStatePayload(int entityId, boolean active) implements CustomPacketPayload {
    public static final Type<HeldToolStatePayload> TYPE = new Type<>(ProlificPainting.id("held_tool_state"));
    public static final StreamCodec<ByteBuf, HeldToolStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HeldToolStatePayload::entityId,
            ByteBufCodecs.BOOL, HeldToolStatePayload::active,
            HeldToolStatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
