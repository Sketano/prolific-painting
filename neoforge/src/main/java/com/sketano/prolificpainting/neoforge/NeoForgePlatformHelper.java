package com.sketano.prolificpainting.neoforge;

import net.minecraft.core.BlockPos;

import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.splotch.EntitySplotches;
import net.minecraft.world.entity.Entity;
import com.sketano.prolificpainting.platform.PlatformHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.network.PacketDistributor;

/** NeoForge side of {@link PlatformHelper}. Listed in META-INF/services. */
public final class NeoForgePlatformHelper implements PlatformHelper {
    @Override
    public ChunkPaintData getPaintData(net.minecraft.world.level.chunk.ChunkAccess chunk) {
        return chunk.getData(NeoForgeAttachments.CHUNK_PAINT);
    }

    /** True while we fire our own claim-check event, so our place listener ignores it. Server thread only. */
    static boolean firingClaimCheck;

    @Override
    public boolean claimsAllowEdit(ServerPlayer player, ServerLevel level, BlockPos pos) {
        // The usual way area tools ask claim mods: a "placed here" event with the block as it is.
        var snapshot = net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, pos);
        var event = new net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent(snapshot, level.getBlockState(pos), player);
        firingClaimCheck = true;
        try {
            return !net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event).isCanceled();
        } finally {
            firingClaimCheck = false;
        }
    }

    @Override
    public boolean hasPaintData(LevelChunk chunk) {
        return chunk.hasData(NeoForgeAttachments.CHUNK_PAINT);
    }

    @Override
    public ChunkPaintData findPaintData(LevelChunk chunk) {
        return chunk.getExistingData(NeoForgeAttachments.CHUNK_PAINT).orElse(null);
    }

    @Override
    public void removePaintData(net.minecraft.world.level.chunk.ChunkAccess chunk) {
        chunk.removeData(NeoForgeAttachments.CHUNK_PAINT);
    }

    @Override
    public EntitySplotches getSplotches(Entity entity) {
        return entity.getData(NeoForgeAttachments.SPLOTCHES);
    }

    @Override
    public boolean hasSplotches(Entity entity) {
        return entity.hasData(NeoForgeAttachments.SPLOTCHES) && !entity.getData(NeoForgeAttachments.SPLOTCHES).isEmpty();
    }

    @Override
    public void removeSplotches(Entity entity) {
        entity.removeData(NeoForgeAttachments.SPLOTCHES);
    }

    @Override
    public void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        // Players watching the entity's chunk; each one is checked for our channel.
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(entity.chunkPosition(), false)) {
            if (player != entity) sendToPlayer(player, payload);
        }
        if (entity instanceof ServerPlayer self) sendToPlayer(self, payload);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        // Skips connections that can't take our packets (fake players from other mods, test players).
        if (player.connection != null && player.connection.hasChannel(payload)) PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public void sendToPlayersTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload payload) {
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(chunkPos, false)) {
            sendToPlayer(player, payload);
        }
    }

    @Override
    public boolean isFakePlayer(net.minecraft.world.entity.player.Player player) {
        return player instanceof net.neoforged.neoforge.common.util.FakePlayer;
    }

    @Override
    public net.minecraft.resources.ResourceLocation skullTexture(net.minecraft.world.level.block.SkullBlock.Type type) {
        // Client only: the renderer class is only loaded when this runs. NeoForge makes the map public.
        return net.minecraft.client.renderer.blockentity.SkullBlockRenderer.SKIN_BY_TYPE.get(type);
    }

    @Override
    public com.sketano.prolificpainting.painting.PaintCarry.CarriedPaint getCarriedPaint(net.minecraft.world.entity.Entity entity) {
        return entity.getExistingData(NeoForgeAttachments.CARRIED_PAINT).orElse(null);
    }

    @Override
    public void setCarriedPaint(net.minecraft.world.entity.Entity entity, com.sketano.prolificpainting.painting.PaintCarry.CarriedPaint paint) {
        entity.setData(NeoForgeAttachments.CARRIED_PAINT, paint);
    }
}
