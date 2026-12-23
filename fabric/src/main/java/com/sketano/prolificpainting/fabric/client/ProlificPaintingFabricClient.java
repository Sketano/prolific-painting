package com.sketano.prolificpainting.fabric.client;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.client.ClientHooks;
import com.sketano.prolificpainting.client.ClientPayloadHandler;
import com.sketano.prolificpainting.client.HeldToolClient;
import com.sketano.prolificpainting.network.ChunkPaintPayload;
import com.sketano.prolificpainting.network.EntitySplotchesPayload;
import com.sketano.prolificpainting.network.FallingPaintPayload;
import com.sketano.prolificpainting.network.HeldToolStatePayload;
import com.sketano.prolificpainting.network.MovingPaintPayload;
import com.sketano.prolificpainting.network.PaintChangePayload;
import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.client.ToolModels;
import com.sketano.prolificpainting.client.texture.PaintableOverlaySource;
import com.sketano.prolificpainting.client.texture.PaintableTextureSource;
import com.sketano.prolificpainting.client.texture.RetimedTextureSource;
import com.sketano.prolificpainting.roller.client.RollerItemRendering;
import com.sketano.prolificpainting.splotch.client.SplotchLayer;
import com.sketano.prolificpainting.spray.client.SprayCanItemRendering;
import com.sketano.prolificpainting.tools.held.HeldTools;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.client.ConfigScreenFactoryRegistry;
import com.sketano.prolificpainting.painted.client.PaintedBlockPick;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.client.player.ClientPickBlockApplyCallback;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.AtlasSourceTypeRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.object.builder.v1.client.model.FabricModelPredicateProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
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
 * Fabric client entry point: packets, client events and rendering registration. What each hook does
 * is in shared code, as on NeoForge. Never loaded on a dedicated server. Hooks Fabric has no event
 * for (paint meter, arm poses, use key, sponge bob, atlas rebuilt, falling blocks) are
 * the client Mixins in fabric/mixin/client.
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
        ClientPlayNetworking.registerGlobalReceiver(MovingPaintPayload.TYPE, (payload, context) -> ClientPayloadHandler.handleMovingPaint(payload));
        ClientPlayNetworking.registerGlobalReceiver(EntitySplotchesPayload.TYPE, (payload, context) -> ClientPayloadHandler.handleSplotches(payload));
        HeldToolClient.sendToServer = payload -> {
            if (ClientPlayNetworking.canSend(payload.type())) ClientPlayNetworking.send(payload);
        };

        // The first click of a press reached a held tool (see HeldToolClient): start painting.
        HeldTools.clientClickPassed = HeldToolClient::clickPassed;
        // Creative Ctrl + pick on a painted block gives it painted. Fabric API's event hands us the
        // stack vanilla picked (block entity data included); we only add the paint.
        ClientPickBlockApplyCallback.EVENT.register((player, hit, stack) -> PaintedBlockPick.paintPicked(stack));
        registerRendering();
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("distanthorizons")) DistantHorizonsFabricClient.init();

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

    private static void registerRendering() {
        // Paintable copies of textures, built when the block atlas is stitched (see assets/minecraft/atlases/blocks.json).
        AtlasSourceTypeRegistry.register(PaintableTextureSource.TYPE_ID, PaintableTextureSource.TYPE);
        AtlasSourceTypeRegistry.register(PaintableOverlaySource.TYPE_ID, PaintableOverlaySource.TYPE);
        AtlasSourceTypeRegistry.register(RetimedTextureSource.TYPE_ID, RetimedTextureSource.TYPE);

        // Painted blocks, painted block items, the painted brush tip and the tool part models.
        FabricModels.register();
        ToolModels.lookup = id -> Minecraft.getInstance().getModelManager().getModel(id);

        // The roller and spray can are drawn by code so the roller can spin and the nozzle press.
        BuiltinItemRendererRegistry.INSTANCE.register(ModContent.paintRoller.get(), RollerItemRendering::render);
        BuiltinItemRendererRegistry.INSTANCE.register(ModContent.sprayCan.get(), SprayCanItemRendering::render);

        ColorProviderRegistry.ITEM.register(ClientHooks.toolColor(), ClientHooks.tintedToolItems().toArray(Item[]::new));
        ColorProviderRegistry.BLOCK.register(ClientHooks.paintLiquidColor(), ModContent.paintCauldron.get(), ModContent.paintBucketBlock.get());
        // The paint bucket and paint gun swap to their "filled" model when they hold paint.
        FabricModelPredicateProviderRegistry.register(ModContent.paintBucket.get(), ProlificPainting.id("filled"), ClientHooks.bucketFilled());
        FabricModelPredicateProviderRegistry.register(ModContent.paintGun.get(), ProlificPainting.id("filled"), ClientHooks.toolFilled());
        FabricModelPredicateProviderRegistry.register(ModContent.detailBrush.get(), ProlificPainting.id("filled"), ClientHooks.toolFilled());
        // The bucket block's model asks for cutout through "render_type", which only NeoForge reads.
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.paintBucketBlock.get(), RenderType.cutout());

        // The paint blob is drawn only as particles.
        EntityRendererRegistry.register(ModContent.paintGlob.get(), NoopRenderer::new);
        // Paint splotches on every living mob and on players.
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) ->
                helper.register(new SplotchLayer<>(renderer)));

        // In-game config screen, shown by Mod Menu when it's installed.
        ConfigScreenFactoryRegistry.INSTANCE.register(ProlificPainting.MOD_ID, ConfigurationScreen::new);
    }
}
