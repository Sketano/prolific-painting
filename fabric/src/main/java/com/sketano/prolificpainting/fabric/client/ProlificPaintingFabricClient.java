package com.sketano.prolificpainting.fabric.client;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.client.ClientHooks;
import com.sketano.prolificpainting.client.ClientPayloadHandler;
import com.sketano.prolificpainting.client.HeldToolClient;
import com.sketano.prolificpainting.network.ChunkPaintPayload;
import com.sketano.prolificpainting.network.EntitySplotchesPayload;
import com.sketano.prolificpainting.network.FallingPaintPayload;
import com.sketano.prolificpainting.network.HeldToolStatePayload;
import com.sketano.prolificpainting.network.PaintChangePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Fabric client entry point: packets from the server and the general client events. Never loaded on
 * a dedicated server. Rendering (painted blocks, tools, splotches, the paint meter) and the
 * hold-to-paint input come with the Fabric rendering step; until then Fabric clients see no paint.
 */
public final class ProlificPaintingFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientHooks.init();

        // Fabric runs these on the render thread already, so no hand-off is needed.
        ClientPlayNetworking.registerGlobalReceiver(ChunkPaintPayload.TYPE, (payload, context) -> ClientPayloadHandler.handleChunk(payload));
        ClientPlayNetworking.registerGlobalReceiver(PaintChangePayload.TYPE, (payload, context) -> ClientPayloadHandler.handleChange(payload));
        ClientPlayNetworking.registerGlobalReceiver(HeldToolStatePayload.TYPE, (payload, context) -> ClientPayloadHandler.handleHeldTool(payload));
        ClientPlayNetworking.registerGlobalReceiver(FallingPaintPayload.TYPE, (payload, context) -> ClientPayloadHandler.handleFallingPaint(payload));
        ClientPlayNetworking.registerGlobalReceiver(EntitySplotchesPayload.TYPE, (payload, context) -> ClientPayloadHandler.handleSplotches(payload));
        HeldToolClient.sendToServer = payload -> {
            if (ClientPlayNetworking.canSend(payload.type())) ClientPlayNetworking.send(payload);
        };

        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientHooks.onClientTick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientHooks.onLoggedOut());
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> ClientHooks.onChunkUnloaded(chunk.getPos()));
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> ClientHooks.onEntityLeave(entity));
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> ClientHooks.appendTooltip(stack, lines));
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return ProlificPainting.id("client_caches");
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager) {
                ClientHooks.onResourcesReloaded();
            }
        });
    }
}
