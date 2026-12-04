package com.sketano.prolificpainting.fabric;

import com.sketano.prolificpainting.fabric.compat.protection.CommonProtectionCompat;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintCarry;
import com.sketano.prolificpainting.platform.PlatformHelper;
import com.sketano.prolificpainting.splotch.EntitySplotches;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;

/** Fabric side of {@link PlatformHelper}. Listed in META-INF/services. */
public final class FabricPlatformHelper implements PlatformHelper {
    /** Checked once: mods can't appear while the game runs. */
    private static final boolean PROTECTION_API = FabricLoader.getInstance().isModLoaded(CommonProtectionCompat.MOD_ID);

    @Override
    public ChunkPaintData getPaintData(ChunkAccess chunk) {
        return chunk.getAttachedOrCreate(FabricAttachments.CHUNK_PAINT);
    }

    @Override
    public ChunkPaintData findPaintData(LevelChunk chunk) {
        return chunk.getAttached(FabricAttachments.CHUNK_PAINT);
    }

    @Override
    public void removePaintData(ChunkAccess chunk) {
        if (chunk.removeAttached(FabricAttachments.CHUNK_PAINT) != null) chunk.setUnsaved(true);
    }

    @Override
    public boolean hasPaintData(LevelChunk chunk) {
        return chunk.hasAttached(FabricAttachments.CHUNK_PAINT);
    }

    @Override
    public boolean claimsAllowEdit(ServerPlayer player, ServerLevel level, BlockPos pos) {
        // Without the API there is no claim mod that speaks it; vanilla spawn protection is checked separately.
        return !PROTECTION_API || CommonProtectionCompat.canEdit(player, level, pos);
    }

    @Override
    public EntitySplotches getSplotches(Entity entity) {
        return entity.getAttachedOrCreate(FabricAttachments.SPLOTCHES);
    }

    @Override
    public boolean hasSplotches(Entity entity) {
        EntitySplotches splotches = entity.getAttached(FabricAttachments.SPLOTCHES);
        return splotches != null && !splotches.isEmpty();
    }

    @Override
    public void removeSplotches(Entity entity) {
        entity.removeAttached(FabricAttachments.SPLOTCHES);
    }

    @Override
    public PaintCarry.CarriedPaint getCarriedPaint(Entity entity) {
        return entity.getAttached(FabricAttachments.CARRIED_PAINT);
    }

    @Override
    public void setCarriedPaint(Entity entity, PaintCarry.CarriedPaint paint) {
        entity.setAttached(FabricAttachments.CARRIED_PAINT, paint);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        // Skips connections that can't take our packets (players without the mod, fake players).
        if (player.connection != null && ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
    }

    @Override
    public void sendToPlayersTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload payload) {
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(chunkPos, false)) {
            sendToPlayer(player, payload);
        }
    }

    @Override
    public void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        // Players watching the entity's chunk, as on NeoForge; each one is checked for our channel.
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(entity.chunkPosition(), false)) {
            if (player != entity) sendToPlayer(player, payload);
        }
        if (entity instanceof ServerPlayer self) sendToPlayer(self, payload);
    }

    @Override
    public boolean isFakePlayer(Player player) {
        return player instanceof FakePlayer;
    }

    @Override
    public ResourceLocation skullTexture(SkullBlock.Type type) {
        // Client only: the accessor (and the renderer class) is only loaded when this runs.
        return com.sketano.prolificpainting.fabric.mixin.client.SkullBlockRendererAccessor.prolificpainting$skinByType().get(type);
    }
}
