package com.sketano.prolificpainting.neoforge;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.palette.PaletteContents;
import com.sketano.prolificpainting.gun.PaintGunItem;
import com.sketano.prolificpainting.network.EntitySplotchesPayload;
import com.sketano.prolificpainting.network.HeldToolStatePayload;
import com.sketano.prolificpainting.network.HoldToolPayload;
import com.sketano.prolificpainting.splotch.EntitySplotches;
import com.sketano.prolificpainting.splotch.SplotchManager;
import com.sketano.prolificpainting.tools.held.HeldTools;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import com.sketano.prolificpainting.palette.PaletteItem;
import com.sketano.prolificpainting.roller.PaintRollerItem;
import com.sketano.prolificpainting.spray.PaintGlobEntity;
import com.sketano.prolificpainting.spray.SprayCanItem;
import com.sketano.prolificpainting.tools.PaintLoad;
import com.sketano.prolificpainting.PaintSettings;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import com.sketano.prolificpainting.cauldron.PaintCauldronBlock;
import com.sketano.prolificpainting.client.ClientPayloadHandler;
import com.sketano.prolificpainting.debug.PaintCommand;
import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.network.ChunkPaintPayload;
import com.sketano.prolificpainting.network.PaintChangePayload;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.bucket.PaintBucketBlock;
import com.sketano.prolificpainting.bucket.PaintBucketItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** NeoForge entry point (both sides). Client-only setup is in {@link com.sketano.prolificpainting.neoforge.client.ProlificPaintingNeoForgeClient}. */
@Mod(ProlificPainting.MOD_ID)
public final class ProlificPaintingNeoForge {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ProlificPainting.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ProlificPainting.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ProlificPainting.MOD_ID);
    private static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ProlificPainting.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ProlificPainting.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ProlificPainting.MOD_ID);
    private static final DeferredRegister<net.minecraft.advancements.CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, ProlificPainting.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProlificPainting.MOD_ID);

    /** Paint saved on each chunk. Chunks with no paint save nothing. */
    public static final Supplier<AttachmentType<ChunkPaintData>> CHUNK_PAINT = ATTACHMENTS.register("chunk_paint",
            () -> AttachmentType.builder(ChunkPaintData::new)
                    .serialize(ChunkPaintData.CODEC, data -> !data.isEmpty())
                    .build());

    /** Paint splotches on an entity. Entities without splotches save nothing. Not kept through death. */
    public static final Supplier<AttachmentType<EntitySplotches>> SPLOTCHES = ATTACHMENTS.register("splotches",
            () -> AttachmentType.builder(EntitySplotches::new)
                    .serialize(EntitySplotches.CODEC, data -> !data.isEmpty())
                    .build());

    /** Paint carried by a falling block entity, put back where it lands. Saved with the entity. */
    public static final Supplier<AttachmentType<com.sketano.prolificpainting.painting.PaintCarry.CarriedPaint>> CARRIED_PAINT = ATTACHMENTS.register("carried_paint",
            () -> AttachmentType.builder(() -> new com.sketano.prolificpainting.painting.PaintCarry.CarriedPaint(0xFFFFFF, false))
                    .serialize(com.sketano.prolificpainting.painting.PaintCarry.CarriedPaint.CODEC)
                    .build());

    static {
        ModContent.paintCauldron = BLOCKS.registerBlock(ModContent.PAINT_CAULDRON_ID, PaintCauldronBlock::new,
                BlockBehaviour.Properties.ofLegacyCopy(Blocks.WATER_CAULDRON));
        var bucketBlock = BLOCKS.registerBlock(ModContent.PAINT_BUCKET_ID, PaintBucketBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.LANTERN).noOcclusion().pushReaction(PushReaction.DESTROY));
        ModContent.paintBucketBlock = bucketBlock;
        // Always registered (same block list with or without Distant Horizons); no item, no drops.
        ModContent.lodPaintBlock = BLOCKS.registerBlock(ModContent.LOD_PAINT_ID, com.sketano.prolificpainting.compat.distanthorizons.LodPaintBlock::new,
                BlockBehaviour.Properties.of().noLootTable());
        ModContent.paintBucket = ITEMS.registerItem(ModContent.PAINT_BUCKET_ID,
                props -> new PaintBucketItem(bucketBlock.get(), props), new Item.Properties().stacksTo(1));
        ModContent.paintRoller = ITEMS.registerItem(ModContent.PAINT_ROLLER_ID, PaintRollerItem::new, new Item.Properties().stacksTo(1));
        ModContent.sprayCan = ITEMS.registerItem(ModContent.SPRAY_CAN_ID, SprayCanItem::new, new Item.Properties().stacksTo(1));
        // Only the creative tab's icon (Sketano's rainbow brush). Not in the tab, no recipe, hidden from recipe viewers.
        ICON = ITEMS.registerSimpleItem("icon");
        ModContent.palette = ITEMS.registerItem(ModContent.PALETTE_ID, PaletteItem::new, new Item.Properties().stacksTo(1));
        ModContent.paintGun = ITEMS.registerItem(ModContent.PAINT_GUN_ID, PaintGunItem::new, new Item.Properties().stacksTo(1));
        ModContent.scrubbingSponge = ITEMS.registerItem(ModContent.SCRUBBING_SPONGE_ID,
                com.sketano.prolificpainting.sponge.ScrubbingSpongeItem::new, new Item.Properties().stacksTo(1));
        com.sketano.prolificpainting.advancement.PaintAdvancements.paintedTrigger = TRIGGERS.register(
                com.sketano.prolificpainting.advancement.PaintAdvancements.PAINTED_ID, com.sketano.prolificpainting.advancement.PlayerTrigger::new);
        com.sketano.prolificpainting.advancement.PaintAdvancements.madeGlowPaintTrigger = TRIGGERS.register(
                com.sketano.prolificpainting.advancement.PaintAdvancements.MADE_GLOW_PAINT_ID, com.sketano.prolificpainting.advancement.PlayerTrigger::new);
        ModContent.paintGlob = ENTITIES.register(ModContent.PAINT_GLOB_ID, () -> EntityType.Builder.<PaintGlobEntity>of(PaintGlobEntity::new, MobCategory.MISC)
                .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build(ModContent.PAINT_GLOB_ID));
        Supplier<DataComponentType<PaintLoad>> paint = COMPONENTS.registerComponentType(ModContent.PAINT_COMPONENT_ID,
                builder -> builder.persistent(PaintLoad.CODEC).networkSynchronized(PaintLoad.STREAM_CODEC));
        ModContent.paint = paint;
        Supplier<DataComponentType<PaletteContents>> palette = COMPONENTS.registerComponentType(ModContent.PALETTE_COMPONENT_ID,
                builder -> builder.persistent(PaletteContents.CODEC).networkSynchronized(PaletteContents.STREAM_CODEC));
        ModContent.paletteContents = palette;
        ModContent.bucketOpen = COMPONENTS.registerComponentType(ModContent.BUCKET_OPEN_COMPONENT_ID,
                builder -> builder.persistent(net.minecraft.util.ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
        ModContent.paintedBlock = COMPONENTS.registerComponentType(ModContent.PAINTED_ID,
                builder -> builder.persistent(com.sketano.prolificpainting.painted.PaintedBlock.CODEC)
                        .networkSynchronized(com.sketano.prolificpainting.painted.PaintedBlock.STREAM_CODEC));
    }

    public ProlificPaintingNeoForge(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        ModContent.sprayLoopSound = SOUNDS.register(ModContent.SPRAY_SOUND_ID,
                () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(ProlificPainting.id(ModContent.SPRAY_SOUND_ID)));
        SOUNDS.register(modBus);
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.prolificpainting"))
                .icon(ProlificPaintingNeoForge::tabIcon)
                .displayItems((params, output) -> {
                    // The vanilla brush is the paint brush (dip it in a paint cauldron); listed so players find it here.
                    output.accept(net.minecraft.world.item.Items.BRUSH);
                    // Turned-off tools stay registered (so worlds load) but are hidden from the tab.
                    if (PaintSettings.paintBucketEnabled) output.accept(ModContent.paintBucket.get());
                    if (PaintSettings.rollerEnabled) output.accept(ModContent.paintRoller.get());
                    if (PaintSettings.sprayCanEnabled) output.accept(ModContent.sprayCan.get());
                    if (PaintSettings.paletteEnabled) output.accept(ModContent.palette.get());
                    if (PaintSettings.paintGunEnabled) output.accept(ModContent.paintGun.get());
                    if (PaintSettings.scrubbingSpongeEnabled) output.accept(ModContent.scrubbingSponge.get());
                })
                .build());
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        TRIGGERS.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, NeoForgeConfig.COMMON_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, NeoForgeConfig.CLIENT_SPEC);
        container.registerConfig(ModConfig.Type.SERVER, NeoForgeConfig.SERVER_SPEC);
        modBus.addListener(NeoForgeConfig::onLoad);
        modBus.addListener(NeoForgeConfig::onReload);
        modBus.addListener(ProlificPaintingNeoForge::registerPayloads);

        // Optional: only touches Distant Horizons classes when DH is installed.
        if (net.neoforged.fml.ModList.get().isLoaded("distanthorizons")) DistantHorizonsNeoForge.init();
        NeoForge.EVENT_BUS.addListener(ProlificPaintingNeoForge::onChunkSent);
        // Block changes: see mixin/LevelChunkMixin (catches changes that skip neighbor updates too).
        NeoForge.EVENT_BUS.addListener(ProlificPaintingNeoForge::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(ProlificPaintingNeoForge::onUseItemOnBlock);
        NeoForge.EVENT_BUS.addListener(ProlificPaintingNeoForge::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(ProlificPaintingNeoForge::onEntityInteract);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> PaintCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            HeldTools.tick(event.getServer());
            SplotchManager.tick();
            com.sketano.prolificpainting.painted.PaintedBlocks.tick();
            com.sketano.prolificpainting.painting.PaintCarry.tick();
            com.sketano.prolificpainting.painting.PistonPaint.tick();
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> {
            com.sketano.prolificpainting.painting.PaintCarry.clear();
            com.sketano.prolificpainting.painting.PistonPaint.clear();
        });
        // Lowest priority: runs only if no other mod cancelled the piston move.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, (net.neoforged.neoforge.event.level.PistonEvent.Pre event) -> {
            if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
                com.sketano.prolificpainting.painting.PistonPaint.onPistonMove(level, event.getPos(), event.getDirection(), event.getPistonMoveType().isExtend);
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.PistonEvent.Post event) -> {
            if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) com.sketano.prolificpainting.painting.PistonPaint.onPistonMoved(level);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.BlockGrowFeatureEvent event) -> {
            if (!event.isCanceled()) com.sketano.prolificpainting.painting.PaintCarry.onGrowFeature(event.getLevel(), event.getPos());
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) -> {
            if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) com.sketano.prolificpainting.painting.PaintCarry.onEntityLeave(level, event.getEntity());
        });
        PaintedBlockEvents.register();
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof LivingEntity living) {
                SplotchManager.onStartTracking(player, living);
            }
            if (event.getEntity() instanceof ServerPlayer player) com.sketano.prolificpainting.painting.PaintCarry.onStartTracking(player, event.getTarget());
        });
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) -> {
            if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity living) SplotchManager.onEntityLoaded(living);
            if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
                com.sketano.prolificpainting.painting.PaintCarry.onEntityJoin(level, event.getEntity(), event.loadedFromDisk());
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) HeldTools.stop(player);
        });
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        // Handlers only ever run on the client; the client classes they touch are loaded lazily.
        registrar.playToClient(ChunkPaintPayload.TYPE, ChunkPaintPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleChunk(payload)));
        registrar.playToClient(PaintChangePayload.TYPE, PaintChangePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleChange(payload)));
        registrar.playToClient(HeldToolStatePayload.TYPE, HeldToolStatePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleHeldTool(payload)));
        registrar.playToClient(com.sketano.prolificpainting.network.FallingPaintPayload.TYPE, com.sketano.prolificpainting.network.FallingPaintPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleFallingPaint(payload)));
        registrar.playToClient(EntitySplotchesPayload.TYPE, EntitySplotchesPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientPayloadHandler.handleSplotches(payload)));
        // Client → server. Validated in HeldTools (the item must really be in that hand and have paint).
        registrar.playToServer(HoldToolPayload.TYPE, HoldToolPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) HeldTools.setHolding(player, payload.active(), payload.hand());
                }));
    }

    private static net.neoforged.neoforge.registries.DeferredItem<Item> ICON;

    /** Sketano's rainbow brush, the mod's icon. */
    private static ItemStack tabIcon() {
        return new ItemStack(ICON.get());
    }

    private static void onChunkSent(ChunkWatchEvent.Sent event) {
        PaintManager.onChunkSent(event.getPlayer(), event.getChunk());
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
    private static void onUseItemOnBlock(net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent event) {
        if (event.getUsePhase() != net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK || event.getPlayer() == null) return;
        InteractionResult result = PaintInteractions.afterBlock(event.getPlayer(), event.getLevel(), event.getPos(), event.getFace(), event.getHand(), event.getItemStack());
        if (result != null) {
            event.cancelWithResult(net.minecraft.world.ItemInteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        }
    }
}
