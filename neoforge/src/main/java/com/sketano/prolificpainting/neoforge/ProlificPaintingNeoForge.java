package com.sketano.prolificpainting.neoforge;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.client.ClientPayloadHandler;
import com.sketano.prolificpainting.config.PaintConfig;
import com.sketano.prolificpainting.debug.PaintCommand;
import com.sketano.prolificpainting.hooks.ServerHooks;
import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.network.ChunkPaintPayload;
import com.sketano.prolificpainting.network.EntitySplotchesPayload;
import com.sketano.prolificpainting.network.FallingPaintPayload;
import com.sketano.prolificpainting.network.HeldToolStatePayload;
import com.sketano.prolificpainting.network.HoldToolPayload;
import com.sketano.prolificpainting.network.MovingPaintPayload;
import com.sketano.prolificpainting.network.PaintChangePayload;
import com.sketano.prolificpainting.network.PaintNetwork;
import com.sketano.prolificpainting.painting.PaintCarry;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.painting.PistonPaint;
import com.sketano.prolificpainting.registry.ModRegistration;
import com.sketano.prolificpainting.tools.held.HeldTools;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockGrowFeatureEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * NeoForge entry point (both sides): registration and event wiring only. What each event does is
 * in shared code (registry/ModRegistration, hooks/ServerHooks, PaintInteractions...), so Fabric
 * does the same. Client-only setup is in {@link com.sketano.prolificpainting.neoforge.client.ProlificPaintingNeoForgeClient}.
 */
@Mod(ProlificPainting.MOD_ID)
public final class ProlificPaintingNeoForge {
    public ProlificPaintingNeoForge(IEventBus modBus, ModContainer container) {
        NeoForgeRegistrar registrar = new NeoForgeRegistrar();
        ModRegistration.registerAll(registrar);
        registrar.register(Registries.CREATIVE_MODE_TAB, ModRegistration.CREATIVE_TAB_ID, () -> CreativeModeTab.builder()
                .title(ModRegistration.CREATIVE_TAB_TITLE)
                .icon(ModRegistration::creativeTabIcon)
                .displayItems((params, output) -> ModRegistration.fillCreativeTab(output))
                .build());
        registrar.registerAll(modBus);
        NeoForgeAttachments.register(modBus);

        container.registerConfig(ModConfig.Type.COMMON, PaintConfig.COMMON_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, PaintConfig.CLIENT_SPEC);
        container.registerConfig(ModConfig.Type.SERVER, PaintConfig.SERVER_SPEC);
        modBus.addListener((ModConfigEvent.Loading event) -> PaintConfig.apply(event.getConfig().getSpec(), false));
        modBus.addListener((ModConfigEvent.Reloading event) -> PaintConfig.apply(event.getConfig().getSpec(), true));
        modBus.addListener(ProlificPaintingNeoForge::registerPayloads);

        // Optional: only touches Distant Horizons classes when DH is installed.
        if (ModList.get().isLoaded("distanthorizons")) DistantHorizonsNeoForge.init();

        // Block changes: see mixin/LevelChunkMixin in common (catches changes that skip neighbor updates too).
        NeoForge.EVENT_BUS.addListener((ChunkWatchEvent.Sent event) -> PaintManager.onChunkSent(event.getPlayer(), event.getChunk()));
        NeoForge.EVENT_BUS.addListener(ProlificPaintingNeoForge::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(ProlificPaintingNeoForge::onUseItemOnBlock);
        NeoForge.EVENT_BUS.addListener(ProlificPaintingNeoForge::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(ProlificPaintingNeoForge::onEntityInteract);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> PaintCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> ServerHooks.onServerTick(event.getServer()));
        // Mobs see painted invisible mobs and players (multiplied in, so other mods' changes still apply).
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent event) ->
                event.modifyVisibility(com.sketano.prolificpainting.splotch.InvisibilityReveal.multiplier(event.getEntity())));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> ServerHooks.onServerStopped());
        // Lowest priority: runs only if no other mod cancelled the piston move.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (PistonEvent.Pre event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                PistonPaint.onPistonMove(level, event.getPos(), event.getDirection(), event.getPistonMoveType().isExtend);
            }
        });
        NeoForge.EVENT_BUS.addListener((PistonEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel level) PistonPaint.onPistonMoved(level, event.getPos());
        });
        NeoForge.EVENT_BUS.addListener((BlockGrowFeatureEvent event) -> {
            if (!event.isCanceled()) PaintCarry.onGrowFeature(event.getLevel(), event.getPos());
        });
        NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent event) -> {
            if (event.getLevel() instanceof ServerLevel level) ServerHooks.onEntityLeave(level, event.getEntity());
        });
        PaintedBlockEvents.register();
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getEntity() instanceof ServerPlayer player) ServerHooks.onStartTracking(player, event.getTarget());
        });
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) ->
                ServerHooks.onEntityJoin(event.getLevel(), event.getEntity(), event.loadedFromDisk()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) ServerHooks.onPlayerLoggedOut(player);
        });
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PaintNetwork.VERSION);
        // Handlers only ever run on the client; the client classes they touch are loaded lazily.
        registrar.playToClient(ChunkPaintPayload.TYPE, ChunkPaintPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleChunk(payload)));
        registrar.playToClient(PaintChangePayload.TYPE, PaintChangePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleChange(payload)));
        registrar.playToClient(HeldToolStatePayload.TYPE, HeldToolStatePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleHeldTool(payload)));
        registrar.playToClient(FallingPaintPayload.TYPE, FallingPaintPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleFallingPaint(payload)));
        registrar.playToClient(MovingPaintPayload.TYPE, MovingPaintPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleMovingPaint(payload)));
        registrar.playToClient(EntitySplotchesPayload.TYPE, EntitySplotchesPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleSplotches(payload)));
        // Client → server. Validated in HeldTools (the item must really be in that hand and have paint).
        registrar.playToServer(HoldToolPayload.TYPE, HoldToolPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) HeldTools.setHolding(player, payload.active(), payload.hand());
                }));
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        InteractionResult result = PaintInteractions.onUseBlock(event.getEntity(), event.getLevel(), event.getPos(),
                event.getFace() == null ? event.getHitVec().getDirection() : event.getFace(), event.getHand(), event.getItemStack());
        if (result != null) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    /** Item use in the air or at a mob that didn't take the click: brush paints / sponge scrubs the mob. */
    private static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        InteractionResult result = PaintInteractions.onUseItem(event.getEntity(), event.getLevel(), event.getHand(), event.getItemStack());
        if (result != null) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    /** Sneak + right-click on a mob: paint or scrub before the mob reacts. */
    private static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        InteractionResult result = PaintInteractions.onSneakUseOnEntity(event.getEntity(), event.getLevel(), event.getHand(), event.getItemStack(), event.getTarget());
        if (result != null) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    /** After the block had its turn (only reached if it has no action of its own, or when sneaking). */
    private static void onUseItemOnBlock(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK || event.getPlayer() == null) return;
        InteractionResult result = PaintInteractions.afterBlock(event.getPlayer(), event.getLevel(), event.getPos(), event.getFace(), event.getHand(), event.getItemStack());
        if (result != null) {
            event.cancelWithResult(ItemInteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        }
    }
}
