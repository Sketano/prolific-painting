package com.sketano.prolificpainting.platform;

import net.minecraft.core.BlockPos;

import com.sketano.prolificpainting.painting.ChunkPaintData;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * The few things NeoForge and Fabric do differently. Shared code only talks to this interface;
 * each loader module ships one implementation, found through Java's ServiceLoader.
 */
public interface PlatformHelper {
    /** The paint stored on this chunk. Never null; empty if nothing is painted. */
    /** Also works on chunks still being generated (worldgen structures). */
    ChunkPaintData getPaintData(net.minecraft.world.level.chunk.ChunkAccess chunk);

    /**
     * Asks protection mods (claims) whether this player may change this block, for paint that
     * arrives without a real right-click or projectile hit (the roller). False if one says no.
     */
    boolean claimsAllowEdit(ServerPlayer player, ServerLevel level, BlockPos pos);

    /** True if the chunk has paint data, without creating any. */
    boolean hasPaintData(LevelChunk chunk);

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    /** Paint splotches stored on an entity (created empty if missing). */
    com.sketano.prolificpainting.splotch.EntitySplotches getSplotches(net.minecraft.world.entity.Entity entity);

    boolean hasSplotches(net.minecraft.world.entity.Entity entity);

    /** Paint carried by an entity (falling blocks), or null. */
    @org.jetbrains.annotations.Nullable
    com.sketano.prolificpainting.painting.PaintCarry.CarriedPaint getCarriedPaint(net.minecraft.world.entity.Entity entity);

    void setCarriedPaint(net.minecraft.world.entity.Entity entity, com.sketano.prolificpainting.painting.PaintCarry.CarriedPaint paint);

    void sendToPlayersTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload payload);

    void sendToPlayersTrackingEntityAndSelf(net.minecraft.world.entity.Entity entity, CustomPacketPayload payload);

    /** True for players simulated by machines (e.g. Create's deployer), which act one click at a time. */
    boolean isFakePlayer(net.minecraft.world.entity.player.Player player);

    /**
     * Client only. The texture vanilla's head renderer uses for a head type (also modded types the
     * loader lets mods register), or null if unknown. Vanilla keeps this table private; loaders open it.
     */
    @org.jetbrains.annotations.Nullable
    net.minecraft.resources.ResourceLocation skullTexture(net.minecraft.world.level.block.SkullBlock.Type type);
}
