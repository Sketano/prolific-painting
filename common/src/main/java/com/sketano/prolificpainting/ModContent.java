package com.sketano.prolificpainting;

import com.sketano.prolificpainting.palette.PaletteContents;
import com.sketano.prolificpainting.spray.PaintGlobEntity;
import com.sketano.prolificpainting.tools.PaintLoad;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Everything the mod registers. Filled in by registry/ModRegistration, which each loader runs with
 * its own Registrar. The suppliers return the registered objects once the loader has registered them.
 */
public final class ModContent {
    public static Supplier<? extends Block> paintCauldron;
    public static Supplier<? extends Block> paintBucketBlock;
    public static Supplier<net.minecraft.sounds.SoundEvent> sprayLoopSound;
    /** The spray can being shaken before spraying after a pause. */
    public static Supplier<net.minecraft.sounds.SoundEvent> sprayRattleSound;
    public static Supplier<net.minecraft.core.component.DataComponentType<com.sketano.prolificpainting.painted.PaintedBlock>> paintedBlock;
    /** Distant Horizons stand-in; never placed in the world. */
    public static Supplier<? extends com.sketano.prolificpainting.compat.distanthorizons.LodPaintBlock> lodPaintBlock;
    public static Supplier<? extends Item> paintBucket;
    public static Supplier<? extends Item> detailBrush;
    public static Supplier<? extends Item> paintRoller;
    public static Supplier<? extends Item> sprayCan;
    public static Supplier<? extends Item> palette;
    public static Supplier<? extends Item> paintGun;
    public static Supplier<? extends Item> scrubbingSponge;
    /** Hidden item used only as the creative tab and advancement tab icon. */
    public static Supplier<? extends Item> modIcon;
    public static Supplier<EntityType<PaintGlobEntity>> paintGlob;
    /** Paint loaded on a tool (brush, roller, spray can). */
    public static Supplier<DataComponentType<PaintLoad>> paint;
    /** Paints held by a palette. */
    public static Supplier<DataComponentType<PaletteContents>> paletteContents;

    public static final String PAINT_CAULDRON_ID = "paint_cauldron";
    public static final String PAINT_BUCKET_ID = "paint_bucket";
    public static final String LOD_PAINT_ID = "lod_paint";
    public static final String SPRAY_SOUND_ID = "item.spray_can.spray";
    public static final String SPRAY_RATTLE_SOUND_ID = "item.spray_can.rattle";
    public static final String PAINTED_ID = "painted";
    public static final String DETAIL_BRUSH_ID = "detail_brush";
    public static final String PAINT_ROLLER_ID = "paint_roller";
    public static final String SPRAY_CAN_ID = "spray_can";
    public static final String PALETTE_ID = "palette";
    public static final String PAINT_GUN_ID = "paint_gun";
    public static final String SCRUBBING_SPONGE_ID = "scrubbing_sponge";
    public static final String ICON_ID = "icon";
    public static final String PAINT_GLOB_ID = "paint_glob";
    public static final String PAINT_COMPONENT_ID = "paint";
    public static final String PALETTE_COMPONENT_ID = "palette";
    /** Paint left in a bucket's opened level, in tool strokes (see BucketContents). */
    public static final String BUCKET_OPEN_COMPONENT_ID = "bucket_open";
    public static Supplier<DataComponentType<Integer>> bucketOpen;

    private ModContent() {}
}
