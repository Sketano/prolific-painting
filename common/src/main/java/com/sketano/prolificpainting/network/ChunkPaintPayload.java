package com.sketano.prolificpainting.network;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintEntry;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;

/**
 * Server → client: all paint in a chunk. Sent once when the player receives the chunk,
 * and only if the chunk has any paint.
 */
public record ChunkPaintPayload(ChunkPos chunkPos, Int2ObjectMap<PaintEntry> entries) implements CustomPacketPayload {
    public static final Type<ChunkPaintPayload> TYPE = new Type<>(ProlificPainting.id("chunk_paint"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Block> BLOCK_CODEC = ByteBufCodecs.registry(Registries.BLOCK);

    public static final StreamCodec<RegistryFriendlyByteBuf, ChunkPaintPayload> STREAM_CODEC = StreamCodec.of(
            ChunkPaintPayload::write, ChunkPaintPayload::read);

    public static ChunkPaintPayload of(ChunkPos pos, ChunkPaintData data) {
        return new ChunkPaintPayload(pos, data.view());
    }

    private static void write(RegistryFriendlyByteBuf buf, ChunkPaintPayload payload) {
        buf.writeLong(payload.chunkPos.toLong());
        buf.writeVarInt(payload.entries.size());
        for (Int2ObjectMap.Entry<PaintEntry> e : payload.entries.int2ObjectEntrySet()) {
            buf.writeInt(e.getIntKey());
            buf.writeMedium(e.getValue().color()); // 3 bytes is exactly RGB
            buf.writeBoolean(e.getValue().glow());
            BLOCK_CODEC.encode(buf, e.getValue().block());
        }
    }

    private static ChunkPaintPayload read(RegistryFriendlyByteBuf buf) {
        ChunkPos pos = new ChunkPos(buf.readLong());
        int count = buf.readVarInt();
        Int2ObjectOpenHashMap<PaintEntry> entries = new Int2ObjectOpenHashMap<>(count);
        for (int i = 0; i < count; i++) {
            int key = buf.readInt();
            int color = buf.readUnsignedMedium();
            boolean glow = buf.readBoolean();
            Block block = BLOCK_CODEC.decode(buf);
            entries.put(key, new PaintEntry(color, glow, block));
        }
        return new ChunkPaintPayload(pos, entries);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
