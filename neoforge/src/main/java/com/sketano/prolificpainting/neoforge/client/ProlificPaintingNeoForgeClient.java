package com.sketano.prolificpainting.neoforge.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.client.ClientHooks;
import com.sketano.prolificpainting.client.HeldToolClient;
import com.sketano.prolificpainting.splotch.client.SplotchLayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import com.sketano.prolificpainting.client.PaintedQuads;
import com.sketano.prolificpainting.client.texture.PaintableOverlaySource;
import com.sketano.prolificpainting.client.texture.RetimedTextureSource;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import com.sketano.prolificpainting.client.texture.PaintableTextureSource;
import java.util.Map;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * NeoForge client entry point: event wiring and NeoForge-only rendering hooks (model wrapping,
 * item renderers, arm poses). What the general events do is in shared ClientHooks. Never loaded on
 * a dedicated server.
 */
@Mod(value = ProlificPainting.MOD_ID, dist = Dist.CLIENT)
public final class ProlificPaintingNeoForgeClient {
    private static final ModelResourceLocation VANILLA_BRUSH = ModelResourceLocation.inventory(ResourceLocation.withDefaultNamespace("brush"));
    private static final ModelResourceLocation PAINTED_BRUSH = ModelResourceLocation.standalone(ProlificPainting.id("item/painted_brush"));

    public ProlificPaintingNeoForgeClient(IEventBus modBus, ModContainer container) {
        // In-game config screen (Mods → Prolific Painting → Config).
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        ClientHooks.init();
        com.sketano.prolificpainting.client.ToolModels.lookup = id -> net.minecraft.client.Minecraft.getInstance().getModelManager()
                .getModel(ModelResourceLocation.standalone(id));
        // NeoForge quads can also switch off ambient occlusion per face: glow paint looks evenly lit.
        PaintedQuads.quadMaker = (original, vertices, sprite, tintIndex, glow) -> new BakedQuad(vertices, tintIndex, original.getDirection(), sprite,
                !glow && original.isShade(), !glow && original.hasAmbientOcclusion());

        modBus.addListener(ProlificPaintingNeoForgeClient::registerSpriteSources);
        modBus.addListener(ProlificPaintingNeoForgeClient::onAtlasStitched);
        modBus.addListener(ProlificPaintingNeoForgeClient::registerModels);
        // Low priority: wrap after other mods have swapped in their own block models, so we see the final ones.
        modBus.addListener(EventPriority.LOW, ProlificPaintingNeoForgeClient::wrapModels);
        modBus.addListener(ProlificPaintingNeoForgeClient::registerBlockColors);
        modBus.addListener(ProlificPaintingNeoForgeClient::registerItemColors);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent event) -> {
            net.neoforged.neoforge.client.IItemDecorator meter = (graphics, font, stack, x, y) -> com.sketano.prolificpainting.client.PaintMeter.render(graphics, stack, x, y);
            for (var item : ClientHooks.paintMeterItems()) event.register(item, meter);
        });
        modBus.addListener(ProlificPaintingNeoForgeClient::registerEntityRenderers);
        modBus.addListener(ProlificPaintingNeoForgeClient::clientSetup);
        modBus.addListener(ProlificPaintingNeoForgeClient::registerItemRenderers);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> ClientHooks.onClientTick());
        if (net.neoforged.fml.ModList.get().isLoaded("distanthorizons")) DistantHorizonsClient.init();
        PaintedBlockItemsClient.register();
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) -> {
            if (event.isUseItem() && com.sketano.prolificpainting.client.HeldToolClient.onUseKey()) {
                event.setCanceled(true);
                event.setSwingHand(false);
            }
        });
        // A press's first click went past the block to a held tool: start painting. Must also see
        // the event after the shared handler has marked it handled (it does, for held tools).
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.NORMAL, true,
                net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent.class, event -> {
            if (event.getLevel().isClientSide() && event.getUsePhase() == net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK
                    && event.getItemStack().getItem() instanceof com.sketano.prolificpainting.tools.held.HeldPaintTool) {
                com.sketano.prolificpainting.client.HeldToolClient.clickPassed();
            }
        });
        // Same for a first click at a mob: it reached the tool's own use, so the mob had no action.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.NORMAL, true,
                net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem.class, event -> {
            if (event.getLevel().isClientSide() && event.getItemStack().getItem() instanceof com.sketano.prolificpainting.tools.held.HeldPaintTool) {
                com.sketano.prolificpainting.client.HeldToolClient.clickPassed();
            }
        });
        // Skins or paint brightness changed: splotch and painted-head textures are rebuilt on next use.
        modBus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((ResourceManagerReloadListener) manager -> ClientHooks.onResourcesReloaded()));
        HeldToolClient.sendToServer = PacketDistributor::sendToServer;
        modBus.addListener(ProlificPaintingNeoForgeClient::addSplotchLayers);

        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload event) -> {
            if (event.getLevel().isClientSide()) ClientHooks.onChunkUnloaded(event.getChunk().getPos());
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientHooks.onLoggedOut());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) -> {
            if (event.getLevel().isClientSide()) ClientHooks.onEntityLeave(event.getEntity());
        });
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> ClientHooks.appendTooltip(event.getItemStack(), event.getToolTip()));
    }

    // --- Painted blocks ---

    private static void registerSpriteSources(RegisterSpriteSourceTypesEvent event) {
        event.register(PaintableTextureSource.TYPE_ID, PaintableTextureSource.TYPE);
        event.register(PaintableOverlaySource.TYPE_ID, PaintableOverlaySource.TYPE);
        event.register(RetimedTextureSource.TYPE_ID, RetimedTextureSource.TYPE);
    }

    /** Forgets Flywheel's painted model copies after a texture reload (set only with Flywheel installed). */
    private static Runnable flywheelReload = () -> {};

    private static void onAtlasStitched(TextureAtlasStitchedEvent event) {
        flywheelReload.run();
        ClientHooks.onAtlasStitched(event.getAtlas());
    }

    /** Paint splotches on every living mob and on players (both skin models). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addSplotchLayers(EntityRenderersEvent.AddLayers event) {
        for (EntityType<?> type : event.getEntityTypes()) {
            if (event.getRenderer(type) instanceof LivingEntityRenderer renderer) renderer.addLayer(new SplotchLayer(renderer));
        }
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof LivingEntityRenderer renderer) renderer.addLayer(new SplotchLayer(renderer));
        }
    }

    // --- Models ---

    private static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(PAINTED_BRUSH);
        for (ResourceLocation id : com.sketano.prolificpainting.roller.client.RollerItemRendering.MODELS) event.register(ModelResourceLocation.standalone(id));
        for (ResourceLocation id : com.sketano.prolificpainting.spray.client.SprayCanItemRendering.MODELS) event.register(ModelResourceLocation.standalone(id));
    }

    private static void wrapModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        // Every block-state model gets the paint wrapper (item and standalone models are left alone).
        int wrapped = 0;
        for (Map.Entry<ModelResourceLocation, BakedModel> entry : models.entrySet()) {
            String variant = entry.getKey().variant();
            if (variant.equals(ModelResourceLocation.INVENTORY_VARIANT) || variant.equals(ModelResourceLocation.STANDALONE_VARIANT)) continue;
            if (entry.getValue() instanceof PaintableBlockModel) continue;
            entry.setValue(new PaintableBlockModel(entry.getValue()));
            wrapped++;
        }
        ProlificPainting.LOGGER.debug("Made {} block models paintable", wrapped);
        wrapBrushModel(models);
        PaintedBlockItemsClient.wrapItemModels(models);
    }

    /** A painted brush shows the tinted tip. The vanilla brush model file is untouched. */
    private static void wrapBrushModel(Map<ModelResourceLocation, BakedModel> models) {
        BakedModel brush = models.get(VANILLA_BRUSH);
        BakedModel painted = models.get(PAINTED_BRUSH);
        if (brush == null || painted == null) {
            ProlificPainting.LOGGER.warn("Couldn't find the brush models; painted brushes will look unpainted.");
            return;
        }
        ItemOverrides overrides = new PaintedBrushOverrides(brush.getOverrides(), painted);
        models.put(VANILLA_BRUSH, new BakedModelWrapper<>(brush) {
            @Override
            public ItemOverrides getOverrides() {
                return overrides;
            }
        });
    }

    /** The roller is drawn by code so its paint cylinder can spin. */
    private static void registerItemRenderers(RegisterClientExtensionsEvent event) {
        RollerItemRenderer renderer = new RollerItemRenderer();
        event.registerItem(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return renderer;
            }

            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
                    net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack) {
                return PaintSettings.animateRoller && com.sketano.prolificpainting.client.HeldToolClient.isHolding(entity)
                        ? ToolArmPoses.ROLLER.getValue() : null;
            }
        }, ModContent.paintRoller.get());
        SprayCanItemRenderer sprayRenderer = new SprayCanItemRenderer();
        event.registerItem(new IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return sprayRenderer;
            }

            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
                    net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack) {
                return PaintSettings.animateSprayCan && com.sketano.prolificpainting.client.HeldToolClient.isHolding(entity)
                        ? ToolArmPoses.SPRAY.getValue() : null;
            }
        }, ModContent.sprayCan.get());
        event.registerItem(new IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
                    net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack) {
                return PaintSettings.animatePaintGun && com.sketano.prolificpainting.client.HeldToolClient.isHolding(entity)
                        ? ToolArmPoses.PAINT_GUN.getValue() : null;
            }
        }, ModContent.paintGun.get());
        // Scrubbing Sponge: moves up and down in first person while scrubbing (added on top of vanilla's hand placement).
        event.registerItem(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.player.LocalPlayer player,
                    net.minecraft.world.entity.HumanoidArm arm, ItemStack itemInHand, float partialTick, float equipProcess, float swingProcess) {
                float offset = com.sketano.prolificpainting.sponge.client.ScrubBob.offset(partialTick);
                if (offset != 0f) poseStack.translate(0f, offset, 0f);
                return false; // vanilla still places the hand as usual
            }
        }, ModContent.scrubbingSponge.get());
    }

    /** The paint bucket item swaps to its "filled" model when it holds paint. */
    private static void clientSetup(FMLClientSetupEvent event) {
        // Optional: Flywheel (bundled with Create) draws machine parts; only touch its classes when it's there.
        if (net.neoforged.fml.ModList.get().isLoaded("flywheel")) {
            com.sketano.prolificpainting.client.ClientPayloadHandler.paintChanged = com.sketano.prolificpainting.neoforge.compat.flywheel.FlywheelPaint::paintChanged;
            com.sketano.prolificpainting.client.ClientPayloadHandler.chunkPaintChanged = com.sketano.prolificpainting.neoforge.compat.flywheel.FlywheelPaint::chunkPaintChanged;
            flywheelReload = com.sketano.prolificpainting.neoforge.compat.flywheel.FlywheelPaint::clear;
            NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post tick) -> com.sketano.prolificpainting.neoforge.compat.flywheel.FlywheelPaint.tick());
        }
        event.enqueueWork(() -> {
            ItemProperties.register(ModContent.paintBucket.get(), ProlificPainting.id("filled"), ClientHooks.bucketFilled());
            ItemProperties.register(ModContent.paintGun.get(), ProlificPainting.id("filled"), ClientHooks.paintGunFilled());
        });
    }

    private static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register(ClientHooks.paintLiquidColor(), ModContent.paintCauldron.get(), ModContent.paintBucketBlock.get());
    }

    private static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(ClientHooks.toolColor(), ClientHooks.tintedToolItems().toArray(Item[]::new));
    }

    private static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // The paint blob is drawn only as particles.
        event.registerEntityRenderer(ModContent.paintGlob.get(), NoopRenderer::new);
    }
}
