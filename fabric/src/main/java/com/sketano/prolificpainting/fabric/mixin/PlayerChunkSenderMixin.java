package com.sketano.prolificpainting.fabric.mixin;

import com.sketano.prolificpainting.painting.PaintManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sends a chunk's paint right after the chunk itself. Fabric's chunk events are about loading, not
 * about a player receiving a chunk, so this hooks the end of vanilla's per-chunk send, where NeoForge
 * fires ChunkWatchEvent.Sent. PaintManager returns at once for chunks without paint.
 */
@Mixin(PlayerChunkSender.class)
abstract class PlayerChunkSenderMixin {
    @Inject(method = "sendChunk", at = @At("TAIL"))
    private static void prolificpainting$sendPaint(ServerGamePacketListenerImpl connection, ServerLevel level, LevelChunk chunk, CallbackInfo ci) {
        PaintManager.onChunkSent(connection.player, chunk);
    }
}
