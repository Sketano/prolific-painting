package com.sketano.prolificpainting.fabric;

import com.sketano.prolificpainting.network.ChunkPaintPayload;
import com.sketano.prolificpainting.network.EntitySplotchesPayload;
import com.sketano.prolificpainting.network.FallingPaintPayload;
import com.sketano.prolificpainting.network.HeldToolStatePayload;
import com.sketano.prolificpainting.network.HoldToolPayload;
import com.sketano.prolificpainting.network.MovingPaintPayload;
import com.sketano.prolificpainting.network.PaintChangePayload;
import com.sketano.prolificpainting.tools.held.HeldTools;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * Our packets on Fabric: the same payloads and codecs as on NeoForge. The client's receivers are in
 * client/ProlificPaintingFabricClient (client classes must not load on a dedicated server).
 */
final class FabricNetworking {
    private FabricNetworking() {}

    static void register() {
        // Server → client
        PayloadTypeRegistry.playS2C().register(ChunkPaintPayload.TYPE, ChunkPaintPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(PaintChangePayload.TYPE, PaintChangePayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(HeldToolStatePayload.TYPE, HeldToolStatePayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(FallingPaintPayload.TYPE, FallingPaintPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(MovingPaintPayload.TYPE, MovingPaintPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(EntitySplotchesPayload.TYPE, EntitySplotchesPayload.STREAM_CODEC);

        // Client → server. Runs on the server thread. Validated in HeldTools (the item must really be in that hand and have paint).
        PayloadTypeRegistry.playC2S().register(HoldToolPayload.TYPE, HoldToolPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HoldToolPayload.TYPE,
                (payload, context) -> HeldTools.setHolding(context.player(), payload.active(), payload.hand()));
    }
}
