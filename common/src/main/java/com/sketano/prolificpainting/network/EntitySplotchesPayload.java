package com.sketano.prolificpainting.network;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.splotch.Splotch;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → clients: the full (small) list of splotches on an entity. Sent only when it changes. */
public record EntitySplotchesPayload(int entityId, List<Splotch> splotches) implements CustomPacketPayload {
    public static final Type<EntitySplotchesPayload> TYPE = new Type<>(ProlificPainting.id("entity_splotches"));
    private static final int MAX = 64;
    public static final StreamCodec<ByteBuf, EntitySplotchesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EntitySplotchesPayload::entityId,
            Splotch.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)), EntitySplotchesPayload::splotches,
            EntitySplotchesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
