package com.sketano.prolificpainting.registry;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.advancement.PaintAdvancements;
import com.sketano.prolificpainting.advancement.PlayerTrigger;
import com.sketano.prolificpainting.bucket.PaintBucketBlock;
import com.sketano.prolificpainting.bucket.PaintBucketItem;
import com.sketano.prolificpainting.cauldron.PaintCauldronBlock;
import com.sketano.prolificpainting.compat.distanthorizons.LodPaintBlock;
import com.sketano.prolificpainting.detail.DetailBrushItem;
import com.sketano.prolificpainting.gun.PaintGunItem;
import com.sketano.prolificpainting.painted.PaintedBlock;
import com.sketano.prolificpainting.palette.PaletteContents;
import com.sketano.prolificpainting.palette.PaletteItem;
import com.sketano.prolificpainting.roller.PaintRollerItem;
import com.sketano.prolificpainting.sponge.ScrubbingSpongeItem;
import com.sketano.prolificpainting.spray.PaintGlobEntity;
import com.sketano.prolificpainting.spray.SprayCanItem;
import com.sketano.prolificpainting.tools.PaintLoad;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Every block, item, entity, sound, data component and advancement trigger the mod adds, with
 * their properties, in one place for both loaders. The loader supplies the {@link Registrar} and
 * fills {@link ModContent} by calling {@link #registerAll}. Loader-only things (data attachments,
 * the creative tab object itself, packets) stay in the loader modules.
 *
 * <p>Registry IDs here are saved in worlds: never rename one (see CLAUDE.md, saved data).
 */
public final class ModRegistration {
    /** Translation key of the creative tab's title. */
    public static final Component CREATIVE_TAB_TITLE = Component.translatable("itemGroup.prolificpainting");
    /** ID of the creative tab ({@code prolificpainting:main}). */
    public static final String CREATIVE_TAB_ID = "main";

    private ModRegistration() {}

    public static void registerAll(Registrar r) {
        // Blocks
        ModContent.paintCauldron = r.register(Registries.BLOCK, ModContent.PAINT_CAULDRON_ID,
                () -> new PaintCauldronBlock(BlockBehaviour.Properties.ofLegacyCopy(Blocks.WATER_CAULDRON)));
        Supplier<PaintBucketBlock> bucketBlock = r.register(Registries.BLOCK, ModContent.PAINT_BUCKET_ID,
                () -> new PaintBucketBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.LANTERN).noOcclusion().pushReaction(PushReaction.DESTROY)));
        ModContent.paintBucketBlock = bucketBlock;
        // Always registered (same block list with or without Distant Horizons); no item, no drops.
        ModContent.lodPaintBlock = r.register(Registries.BLOCK, ModContent.LOD_PAINT_ID,
                () -> new LodPaintBlock(BlockBehaviour.Properties.of().noLootTable()));

        // Items
        ModContent.paintBucket = r.register(Registries.ITEM, ModContent.PAINT_BUCKET_ID,
                () -> new PaintBucketItem(bucketBlock.get(), new Item.Properties().stacksTo(1)));
        ModContent.detailBrush = r.register(Registries.ITEM, ModContent.DETAIL_BRUSH_ID, () -> new DetailBrushItem(new Item.Properties().stacksTo(1)));
        ModContent.paintRoller = r.register(Registries.ITEM, ModContent.PAINT_ROLLER_ID, () -> new PaintRollerItem(new Item.Properties().stacksTo(1)));
        ModContent.sprayCan = r.register(Registries.ITEM, ModContent.SPRAY_CAN_ID, () -> new SprayCanItem(new Item.Properties().stacksTo(1)));
        // Only the creative tab's icon (Sketano's rainbow brush). Not in the tab, no recipe, hidden from recipe viewers.
        ModContent.modIcon = r.register(Registries.ITEM, ModContent.ICON_ID, () -> new Item(new Item.Properties()));
        ModContent.palette = r.register(Registries.ITEM, ModContent.PALETTE_ID, () -> new PaletteItem(new Item.Properties().stacksTo(1)));
        ModContent.paintGun = r.register(Registries.ITEM, ModContent.PAINT_GUN_ID, () -> new PaintGunItem(new Item.Properties().stacksTo(1)));
        ModContent.scrubbingSponge = r.register(Registries.ITEM, ModContent.SCRUBBING_SPONGE_ID,
                () -> new ScrubbingSpongeItem(new Item.Properties().stacksTo(1)));

        // Advancement triggers
        PaintAdvancements.paintedTrigger = r.register(Registries.TRIGGER_TYPE, PaintAdvancements.PAINTED_ID, PlayerTrigger::new);
        PaintAdvancements.madeGlowPaintTrigger = r.register(Registries.TRIGGER_TYPE, PaintAdvancements.MADE_GLOW_PAINT_ID, PlayerTrigger::new);

        // Entities
        ModContent.paintGlob = r.register(Registries.ENTITY_TYPE, ModContent.PAINT_GLOB_ID,
                () -> EntityType.Builder.<PaintGlobEntity>of(PaintGlobEntity::new, MobCategory.MISC)
                        .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build(ModContent.PAINT_GLOB_ID));

        // Data components (saved on items and synced to clients)
        ModContent.paint = component(r, ModContent.PAINT_COMPONENT_ID,
                builder -> builder.persistent(PaintLoad.CODEC).networkSynchronized(PaintLoad.STREAM_CODEC));
        ModContent.paletteContents = component(r, ModContent.PALETTE_COMPONENT_ID,
                builder -> builder.persistent(PaletteContents.CODEC).networkSynchronized(PaletteContents.STREAM_CODEC));
        ModContent.bucketOpen = component(r, ModContent.BUCKET_OPEN_COMPONENT_ID,
                builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));
        ModContent.paintedBlock = component(r, ModContent.PAINTED_ID,
                builder -> builder.persistent(PaintedBlock.CODEC).networkSynchronized(PaintedBlock.STREAM_CODEC));

        // Sounds
        ModContent.sprayLoopSound = r.register(Registries.SOUND_EVENT, ModContent.SPRAY_SOUND_ID,
                () -> SoundEvent.createVariableRangeEvent(ProlificPainting.id(ModContent.SPRAY_SOUND_ID)));
        ModContent.sprayRattleSound = r.register(Registries.SOUND_EVENT, ModContent.SPRAY_RATTLE_SOUND_ID,
                () -> SoundEvent.createVariableRangeEvent(ProlificPainting.id(ModContent.SPRAY_RATTLE_SOUND_ID)));
    }

    private static <D> Supplier<DataComponentType<D>> component(Registrar r, String id, UnaryOperator<DataComponentType.Builder<D>> builder) {
        return r.register(Registries.DATA_COMPONENT_TYPE, id, () -> builder.apply(DataComponentType.<D>builder()).build());
    }

    /** The creative tab's icon: Sketano's rainbow brush. */
    public static ItemStack creativeTabIcon() {
        return new ItemStack(ModContent.modIcon.get());
    }

    /** What the creative tab lists, in order. */
    public static void fillCreativeTab(CreativeModeTab.Output output) {
        // The vanilla brush is the paint brush (dip it in a paint cauldron); listed so players find it here.
        output.accept(Items.BRUSH);
        // Turned-off tools stay registered (so worlds load) but are hidden from the tab.
        if (PaintSettings.detailBrushEnabled) output.accept(ModContent.detailBrush.get());
        if (PaintSettings.paintBucketEnabled) output.accept(ModContent.paintBucket.get());
        if (PaintSettings.rollerEnabled) output.accept(ModContent.paintRoller.get());
        if (PaintSettings.sprayCanEnabled) output.accept(ModContent.sprayCan.get());
        if (PaintSettings.paletteEnabled) output.accept(ModContent.palette.get());
        if (PaintSettings.paintGunEnabled) output.accept(ModContent.paintGun.get());
        if (PaintSettings.scrubbingSpongeEnabled) output.accept(ModContent.scrubbingSponge.get());
    }
}
