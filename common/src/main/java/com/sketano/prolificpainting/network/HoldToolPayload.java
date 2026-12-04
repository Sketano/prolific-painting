package com.sketano.prolificpainting.network;

import com.sketano.prolificpainting.ProlificPainting;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;

/** Client → server: the use button went down or up while holding a roller / spray can / paint gun. Sent only on change. */
public record HoldToolPayload(boolean active, boolean mainHand) implements CustomPacketPayload {
    public static final Type<HoldToolPayload> TYPE = new Type<>(ProlificPainting.id("hold_tool"));
    public static final StreamCodec<ByteBuf, HoldToolPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, HoldToolPayload::active,
            ByteBufCodecs.BOOL, HoldToolPayload::mainHand,
            HoldToolPayload::new);

    public InteractionHand hand() {
        return mainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
