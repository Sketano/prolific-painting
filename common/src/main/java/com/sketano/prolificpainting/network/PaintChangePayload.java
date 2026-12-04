package com.sketano.prolificpainting.network;

import com.sketano.prolificpainting.ProlificPainting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;

/**
 * Server → client: one block was painted or scrubbed. Only sent when something changes.
 *
 * @param painted false means the paint was removed (color, glow and block are ignored)
 */
public record PaintChangePayload(BlockPos pos, boolean painted, int color, boolean glow, Block block) implements CustomPacketPayload {
    public static final Type<PaintChangePayload> TYPE = new Type<>(ProlificPainting.id("paint_change"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PaintChangePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PaintChangePayload::pos,
            ByteBufCodecs.BOOL, PaintChangePayload::painted,
            ByteBufCodecs.INT, PaintChangePayload::color,
            ByteBufCodecs.BOOL, PaintChangePayload::glow,
            ByteBufCodecs.registry(Registries.BLOCK), PaintChangePayload::block,
            PaintChangePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
