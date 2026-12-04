package com.sketano.prolificpainting.fabric;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.config.PaintConfig;
import com.sketano.prolificpainting.debug.PaintCommand;
import com.sketano.prolificpainting.hooks.ServerHooks;
import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.painted.PaintedBlocks;
import com.sketano.prolificpainting.registry.ModRegistration;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeConfigRegistry;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeModConfigEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.neoforged.fml.config.ModConfig;

/**
 * Fabric entry point (both sides): registration and event wiring only, mirroring
 * ProlificPaintingNeoForge. What each event does is in shared code. Events Fabric doesn't have are
 * Mixins in fabric/mixin (see each one for why).
 */
public final class ProlificPaintingFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        FabricRegistrar registrar = new FabricRegistrar();
        ModRegistration.registerAll(registrar);
        registrar.register(Registries.CREATIVE_MODE_TAB, ModRegistration.CREATIVE_TAB_ID, () -> FabricItemGroup.builder()
                .title(ModRegistration.CREATIVE_TAB_TITLE)
                .icon(ModRegistration::creativeTabIcon)
                .displayItems((params, output) -> ModRegistration.fillCreativeTab(output))
                .build());
        FabricAttachments.register();
        FabricNetworking.register();
        registerConfig();

        // Clicks. Fabric's callbacks run on both sides, before the block's own action (like NeoForge's
        // RightClickBlock); the "after the block" click is mixin/ItemStackMixin.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> orPass(PaintInteractions.onUseBlock(player, level,
                hit.getBlockPos(), hit.getDirection(), hand, player.getItemInHand(hand))));
        UseItemCallback.EVENT.register((player, level, hand) -> {
            // Client: a first click at a mob or the air reached the held tool, so hold-to-paint may start.
            if (level.isClientSide() && player.getItemInHand(hand).getItem() instanceof com.sketano.prolificpainting.tools.held.HeldPaintTool) {
                com.sketano.prolificpainting.tools.held.HeldTools.clientClickPassed.run();
            }
            InteractionResult result = PaintInteractions.onUseItem(player, level, hand, player.getItemInHand(hand));
            return result == null ? InteractionResultHolder.pass(player.getItemInHand(hand))
                    : new InteractionResultHolder<>(result, player.getItemInHand(hand));
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> orPass(PaintInteractions.onSneakUseOnEntity(player, level,
                hand, player.getItemInHand(hand), entity)));

        // Optional: only touches Distant Horizons classes when DH is installed.
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("distanthorizons")) {
            com.sketano.prolificpainting.fabric.compat.distanthorizons.DistantHorizonsFabric.init();
        }
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> PaintCommand.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(ServerHooks::onServerTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ServerHooks.onServerStopped());
        // Fabric doesn't say whether an entity was loaded from disk or just spawned; the shared code copes (see PaintCarry).
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> ServerHooks.onEntityJoin(level, entity, false));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> ServerHooks.onEntityLeave(level, entity));
        EntityTrackingEvents.START_TRACKING.register((target, player) -> ServerHooks.onStartTracking(player, target));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ServerHooks.onPlayerLoggedOut(handler.player));
        // Breaking: note the paint before the block is gone, for Silk Touch drops (mixin/BlockMixin).
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            if (level instanceof ServerLevel server) PaintedBlocks.onBreaking(server, pos);
            return true;
        });
    }

    /** The same three config files as on NeoForge, through Forge Config API Port. */
    private static void registerConfig() {
        NeoForgeConfigRegistry.INSTANCE.register(ProlificPainting.MOD_ID, ModConfig.Type.COMMON, PaintConfig.COMMON_SPEC);
        NeoForgeConfigRegistry.INSTANCE.register(ProlificPainting.MOD_ID, ModConfig.Type.CLIENT, PaintConfig.CLIENT_SPEC);
        NeoForgeConfigRegistry.INSTANCE.register(ProlificPainting.MOD_ID, ModConfig.Type.SERVER, PaintConfig.SERVER_SPEC);
        NeoForgeModConfigEvents.loading(ProlificPainting.MOD_ID).register(config -> PaintConfig.apply(config.getSpec(), false));
        NeoForgeModConfigEvents.reloading(ProlificPainting.MOD_ID).register(config -> PaintConfig.apply(config.getSpec(), true));
    }

    private static InteractionResult orPass(InteractionResult result) {
        return result == null ? InteractionResult.PASS : result;
    }
}
