package com.sketano.prolificpainting.config;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The mod's three config files, shared by both loaders so files and keys are identical:
 * NeoForge has this config system built in, and on Fabric the required Forge Config API Port mod
 * provides the same classes. Each loader registers the three specs and calls {@link #apply} when a
 * file loads or changes. Values are copied into {@link PaintSettings} so shared code can read them.
 * Out-of-range values are corrected by the config system with a warning in the log, never a crash.
 * Editable in game: Mods → Prolific Painting → Config.
 */
public final class PaintConfig {
    // config/prolificpainting-common.toml
    public static final ModConfigSpec COMMON_SPEC;
    private static final ModConfigSpec.IntValue STROKES_PER_DIP, DIP_COOLDOWN_TICKS;
    private static final ModConfigSpec.BooleanValue VANILLA_WET_SPONGE_SCRUBS;
    private static final ModConfigSpec.BooleanValue DEBUG_DYE_CLICKS;
    private static final ModConfigSpec.BooleanValue DETAIL_BRUSH_ENABLED, ROLLER_ENABLED, SPRAY_CAN_ENABLED, PALETTE_ENABLED, GLOW_PAINT_ENABLED, PAINT_BUCKET_ENABLED, SCRUBBING_SPONGE_ENABLED;
    private static final ModConfigSpec.IntValue DETAIL_BRUSH_STROKES_PER_DIP, ROLLER_STROKES_PER_DIP, ROLLER_RADIUS, ROLLER_INTERVAL, SPRAY_SHOTS_PER_FILL, SPRAY_INTERVAL, PALETTE_STROKES_PER_SLOT, BUCKET_STROKES_PER_LEVEL, SCRUBBING_SPONGE_INTERVAL;
    private static final ModConfigSpec.DoubleValue ROLLER_BONUS_REACH;
    private static final ModConfigSpec.BooleanValue ENTITY_PAINT_ENABLED, PAINT_PLAYERS, PAINT_GUN_ENABLED;
    private static final ModConfigSpec.BooleanValue DH_PAINT, CLAIM_CHECK, PAINTED_BLOCK_ITEMS, STRUCTURE_PAINT, CREATE_PAINT, SABLE_PAINT, FALLING_BLOCK_PAINT, PAINTED_SAPLING_TREES, PAINT_ON_MAPS;
    private static final ModConfigSpec.IntValue DH_UPDATE_TICKS;
    private static final ModConfigSpec.IntValue MAX_SPLOTCHES, SPLOTCH_SECONDS, RAIN_WASH, WATER_WASH, GUN_SHOTS, GUN_COOLDOWN;
    private static final ModConfigSpec.DoubleValue GUN_DAMAGE, VISCOSITY_DAMAGE;

    // config/prolificpainting-client.toml
    public static final ModConfigSpec CLIENT_SPEC;
    /** Per-world rules the client needs too; NeoForge saves these with the world and sends them to players. */
    public static final ModConfigSpec SERVER_SPEC;
    private static final ModConfigSpec.BooleanValue PAINT_REVEALS_INVISIBLE, PAINT_REVEALS_INVISIBLE_TO_MOBS;
    private static final ModConfigSpec.DoubleValue PAINT_BRIGHTNESS;
    private static final ModConfigSpec.BooleanValue ANIMATE_ROLLER, ANIMATE_SPRAY_CAN, ANIMATE_PAINT_GUN, ANIMATE_SCRUBBING_SPONGE, ANIMATE_BRUSH, ANIMATE_PALETTE, ANIMATE_DIPPING, SHOW_PAINT_METER, PAINTED_PARTICLES, SHOW_SPLOTCHES, SPLOTCHES_WHERE_HIT, PAINT_BLOCK_ENTITIES;
    private static final ModConfigSpec.DoubleValue SPRAY_SOUND_VOLUME;

    static {
        String key = ProlificPainting.MOD_ID + ".configuration.";
        ModConfigSpec.Builder common = new ModConfigSpec.Builder();
        STROKES_PER_DIP = common
                .comment("How many blocks one dip of a brush in a paint cauldron can paint.")
                .translation(key + "strokesPerDip")
                .defineInRange("strokesPerDip", PaintSettings.DEFAULT_STROKES_PER_DIP,
                        PaintSettings.MIN_STROKES_PER_DIP, PaintSettings.MAX_STROKES_PER_DIP);
        DIP_COOLDOWN_TICKS = common
                .comment("Ticks a tool can't paint right after it's dipped (20 ticks = 1 second), so holding the click doesn't paint around the cauldron. 0 turns it off.")
                .translation(key + "dipCooldownTicks")
                .defineInRange("dipCooldownTicks", PaintSettings.DEFAULT_DIP_COOLDOWN_TICKS, 0, PaintSettings.MAX_DIP_COOLDOWN_TICKS);
        VANILLA_WET_SPONGE_SCRUBS = common
                .comment("Whether a wet sponge scrubs paint off blocks (it never wears out).")
                .translation(key + "vanillaWetSpongeScrubs")
                .define("vanillaWetSpongeScrubs", PaintSettings.DEFAULT_VANILLA_WET_SPONGE_SCRUBS);
        common.comment("Tools. A tool that's turned off still exists (so worlds load) but does nothing.").push("tools");
        DETAIL_BRUSH_ENABLED = common.comment("Enable the Detail Brush (paints one face of a block).").translation(key + "detailBrushEnabled")
                .define("detailBrushEnabled", PaintSettings.DEFAULT_TOOL_ENABLED);
        DETAIL_BRUSH_STROKES_PER_DIP = common.comment("How many block faces one dip of a Detail Brush can paint.").translation(key + "detailBrushStrokesPerDip")
                .defineInRange("detailBrushStrokesPerDip", PaintSettings.DEFAULT_STROKES_PER_DIP,
                        PaintSettings.MIN_STROKES_PER_DIP, PaintSettings.MAX_STROKES_PER_DIP);
        ROLLER_ENABLED = common.comment("Enable the paint roller.").translation(key + "rollerEnabled")
                .define("rollerEnabled", PaintSettings.DEFAULT_TOOL_ENABLED);
        ROLLER_STROKES_PER_DIP = common.comment("How many blocks one dip of a roller can paint.").translation(key + "rollerStrokesPerDip")
                .defineInRange("rollerStrokesPerDip", PaintSettings.DEFAULT_ROLLER_STROKES_PER_DIP,
                        PaintSettings.MIN_STROKES_PER_DIP, PaintSettings.MAX_STROKES_PER_DIP);
        ROLLER_RADIUS = common.comment("Roller patch size: 0 = single block, 1 = 3x3, 2 = 5x5, 3 = 7x7.").translation(key + "rollerRadius")
                .defineInRange("rollerRadius", PaintSettings.DEFAULT_ROLLER_RADIUS, PaintSettings.MIN_ROLLER_RADIUS, PaintSettings.MAX_ROLLER_RADIUS);
        ROLLER_BONUS_REACH = common.comment("How many blocks further than normal a roller reaches.").translation(key + "rollerBonusReach")
                .defineInRange("rollerBonusReach", PaintSettings.DEFAULT_ROLLER_BONUS_REACH,
                        PaintSettings.MIN_ROLLER_BONUS_REACH, PaintSettings.MAX_ROLLER_BONUS_REACH);
        ROLLER_INTERVAL = common.comment("While the roller is held down: ticks between paint passes. 1 = every tick.").translation(key + "rollerInterval")
                .defineInRange("rollerInterval", PaintSettings.DEFAULT_ROLLER_INTERVAL, PaintSettings.MIN_TOOL_INTERVAL, PaintSettings.MAX_TOOL_INTERVAL);
        SPRAY_CAN_ENABLED = common.comment("Enable the spray can.").translation(key + "sprayCanEnabled")
                .define("sprayCanEnabled", PaintSettings.DEFAULT_TOOL_ENABLED);
        SPRAY_SHOTS_PER_FILL = common.comment("Shots one fill of a spray can holds.").translation(key + "sprayShotsPerFill")
                .defineInRange("sprayShotsPerFill", PaintSettings.DEFAULT_SPRAY_SHOTS_PER_FILL,
                        PaintSettings.MIN_STROKES_PER_DIP, PaintSettings.MAX_STROKES_PER_DIP);
        SPRAY_INTERVAL = common.comment("While the spray can is held down: ticks between paint blobs (20 ticks = 1 second).",
                        "The first blob always fires instantly.").translation(key + "sprayInterval")
                .defineInRange("sprayInterval", PaintSettings.DEFAULT_SPRAY_INTERVAL, PaintSettings.MIN_TOOL_INTERVAL, PaintSettings.MAX_TOOL_INTERVAL);
        PALETTE_ENABLED = common.comment("Enable the palette.").translation(key + "paletteEnabled")
                .define("paletteEnabled", PaintSettings.DEFAULT_TOOL_ENABLED);
        PALETTE_STROKES_PER_SLOT = common.comment("How many blocks one palette slot holds after a dip.").translation(key + "paletteStrokesPerSlot")
                .defineInRange("paletteStrokesPerSlot", PaintSettings.DEFAULT_PALETTE_STROKES_PER_SLOT,
                        PaintSettings.MIN_STROKES_PER_DIP, PaintSettings.MAX_STROKES_PER_DIP);
        GLOW_PAINT_ENABLED = common.comment("Enable glow paint (glow ink sac + paint cauldron).").translation(key + "glowPaintEnabled")
                .define("glowPaintEnabled", PaintSettings.DEFAULT_TOOL_ENABLED);
        PAINT_BUCKET_ENABLED = common.comment("Enable the paint bucket.").translation(key + "paintBucketEnabled")
                .define("paintBucketEnabled", PaintSettings.DEFAULT_TOOL_ENABLED);
        BUCKET_STROKES_PER_LEVEL = common.comment("A tool painting straight from a paint bucket in the other hand: strokes (or shots) per bucket level.",
                        "A bucket holds 12 levels of one paint.").translation(key + "bucketStrokesPerLevel")
                .defineInRange("bucketStrokesPerLevel", PaintSettings.DEFAULT_BUCKET_STROKES_PER_LEVEL,
                        PaintSettings.MIN_STROKES_PER_DIP, PaintSettings.MAX_STROKES_PER_DIP);
        SCRUBBING_SPONGE_ENABLED = common.comment("Enable the Scrubbing Sponge (hold right-click to scrub paint off blocks and mobs).")
                .translation(key + "scrubbingSpongeEnabled").define("scrubbingSpongeEnabled", PaintSettings.DEFAULT_TOOL_ENABLED);
        SCRUBBING_SPONGE_INTERVAL = common.comment("While the Scrubbing Sponge is held down: ticks between scrubs, one block or mob each (20 ticks = 1 second).")
                .translation(key + "scrubbingSpongeInterval")
                .defineInRange("scrubbingSpongeInterval", PaintSettings.DEFAULT_SCRUBBING_SPONGE_INTERVAL, PaintSettings.MIN_TOOL_INTERVAL, PaintSettings.MAX_TOOL_INTERVAL);
        common.pop();
        common.comment("Painting mobs and players (splotches). Paint on entities always wears off.").push("entities");
        ENTITY_PAINT_ENABLED = common.comment("Paint blobs leave splotches on mobs.").translation(key + "entityPaintEnabled")
                .define("entityPaintEnabled", true);
        PAINT_PLAYERS = common.comment("Paint blobs leave splotches on players too.").translation(key + "paintPlayers")
                .define("paintPlayers", true);
        MAX_SPLOTCHES = common.comment("Most splotches one mob can have. When it is full, the oldest paint fades out over a second and a half to make room.").translation(key + "maxSplotches")
                .defineInRange("maxSplotches", PaintSettings.DEFAULT_MAX_SPLOTCHES, PaintSettings.MIN_MAX_SPLOTCHES, PaintSettings.MAX_MAX_SPLOTCHES);
        SPLOTCH_SECONDS = common.comment("How long a splotch lasts in dry weather, in seconds.").translation(key + "splotchSeconds")
                .defineInRange("splotchSeconds", PaintSettings.DEFAULT_SPLOTCH_SECONDS, PaintSettings.MIN_SPLOTCH_SECONDS, PaintSettings.MAX_SPLOTCH_SECONDS);
        RAIN_WASH = common.comment("Rain wears paint off this many times faster.").translation(key + "rainWashMultiplier")
                .defineInRange("rainWashMultiplier", PaintSettings.DEFAULT_RAIN_WASH, PaintSettings.MIN_WASH, PaintSettings.MAX_WASH);
        WATER_WASH = common.comment("Being in water wears paint off this many times faster.").translation(key + "waterWashMultiplier")
                .defineInRange("waterWashMultiplier", PaintSettings.DEFAULT_WATER_WASH, PaintSettings.MIN_WASH, PaintSettings.MAX_WASH);
        common.pop();
        common.comment("Paint gun.").push("paintGun");
        PAINT_GUN_ENABLED = common.comment("Enable the paint gun.").translation(key + "paintGunEnabled")
                .define("paintGunEnabled", PaintSettings.DEFAULT_TOOL_ENABLED);
        GUN_SHOTS = common.comment("Shots one fill of the paint gun holds.").translation(key + "paintGunShotsPerFill")
                .defineInRange("paintGunShotsPerFill", PaintSettings.DEFAULT_GUN_SHOTS_PER_FILL, PaintSettings.MIN_STROKES_PER_DIP, PaintSettings.MAX_STROKES_PER_DIP);
        GUN_COOLDOWN = common.comment("Ticks between shots while held (the Spray enchantment fires every tick).").translation(key + "paintGunCooldown")
                .defineInRange("paintGunCooldown", PaintSettings.DEFAULT_GUN_COOLDOWN, PaintSettings.MIN_TOOL_INTERVAL, PaintSettings.MAX_TOOL_INTERVAL);
        GUN_DAMAGE = common.comment("Damage per hit (half-hearts). Normal invulnerability after each hit still applies.").translation(key + "paintGunDamage")
                .defineInRange("paintGunDamage", PaintSettings.DEFAULT_GUN_DAMAGE, PaintSettings.MIN_GUN_DAMAGE, PaintSettings.MAX_GUN_DAMAGE);
        VISCOSITY_DAMAGE = common.comment("Extra damage per level of Viscosity.").translation(key + "viscosityDamagePerLevel")
                .defineInRange("viscosityDamagePerLevel", PaintSettings.DEFAULT_VISCOSITY_DAMAGE, PaintSettings.MIN_GUN_DAMAGE, PaintSettings.MAX_GUN_DAMAGE);
        common.pop();
        PAINTED_BLOCK_ITEMS = common.comment("Breaking a painted block with Silk Touch drops it painted, and placing a painted block item paints it.",
                        "Off: painted blocks always drop plain (painted items you already have place as plain blocks).")
                .translation(key + "paintedBlockItems").define("paintedBlockItems", true);
        STRUCTURE_PAINT = common.comment("Saving a structure (structure block, /place) keeps its paint, and placing it again",
                        "(also datapack/worldgen structures) re-applies the paint. Off: structures are saved and placed without paint.")
                .translation(key + "structurePaint").define("structurePaint", true);
        PAINT_ON_MAPS = common.comment("Painted blocks show their paint's color on maps (and in map mods that use vanilla map colors).")
                .translation(key + "paintOnMaps").define("paintOnMaps", true);
        FALLING_BLOCK_PAINT = common.comment("Falling blocks (sand, gravel, anvils...) keep their paint while falling and land painted.")
                .translation(key + "fallingBlockPaint").define("fallingBlockPaint", true);
        PAINTED_SAPLING_TREES = common.comment("A painted sapling, fungus or mushroom grows into a tree painted the same color.")
                .translation(key + "paintedSaplingTrees").define("paintedSaplingTrees", true);
        CREATE_PAINT = common.comment("Create (ignored when it isn't installed): paint moves with contraptions and comes back when they stop.")
                .translation(key + "createPaint").define("createPaint", true);
        SABLE_PAINT = common.comment("Sable (ignored when it isn't installed): paint moves with blocks turned into sub-levels.")
                .translation(key + "sablePaint").define("sablePaint", true);
        CLAIM_CHECK = common.comment("Before the roller paints a block, ask claim/protection mods by firing a block-place event",
                        "(the usual way area tools do it). Side effect: mods that count placed blocks (quests, stats) may count roller strokes.",
                        "The brush and paint projectiles are always protected through their own right-click and hit events.")
                .translation(key + "claimCheck").define("claimCheck", true);
        common.comment("Distant Horizons (ignored when it isn't installed). Set on whichever side builds LODs:",
                "the server if DH runs there, otherwise each client.").push("distantHorizons");
        DH_PAINT = common.comment("Painted blocks show their paint in distant (LOD) terrain.",
                        "Turning it off only affects LODs built from then on.").translation(key + "distantHorizonsPaint")
                .define("distantHorizonsPaint", true);
        DH_UPDATE_TICKS = common.comment("How often (in ticks) chunks with changed paint are handed to DH to rebuild.").translation(key + "dhUpdateTicks")
                .defineInRange("dhUpdateTicks", PaintSettings.DEFAULT_DH_UPDATE_TICKS, PaintSettings.MIN_DH_UPDATE_TICKS, PaintSettings.MAX_DH_UPDATE_TICKS);
        common.pop();
        DEBUG_DYE_CLICKS = common
                .comment("Testing shortcut: sneak + use a dye on a block to paint it without a brush.")
                .translation(key + "debugDyeClicks")
                .define("debugDyeClicks", PaintSettings.DEFAULT_DEBUG_DYE_CLICKS);
        COMMON_SPEC = common.build();

        ModConfigSpec.Builder client = new ModConfigSpec.Builder();
        PAINT_BRIGHTNESS = client
                .comment("Average brightness of painted textures. Higher = purer, brighter paint colors;",
                        "lower = more of the original texture's dark detail shows through.")
                .translation(key + "paintBrightness")
                .defineInRange("paintBrightness", PaintSettings.DEFAULT_PAINT_BRIGHTNESS,
                        PaintSettings.MIN_PAINT_BRIGHTNESS, PaintSettings.MAX_PAINT_BRIGHTNESS);
        ANIMATE_ROLLER = client
                .comment("Spin the paint roller's cylinder while rolling, and push it back and forth in first person. Turn off for less motion on screen.")
                .translation(key + "animateRoller")
                .define("animateRoller", PaintSettings.DEFAULT_ANIMATE_ROLLER);
        SPRAY_SOUND_VOLUME = client.comment("Volume of the spray can's hiss (0 = silent), on top of the Players volume slider.")
                .translation(key + "spraySoundVolume").defineInRange("spraySoundVolume", PaintSettings.DEFAULT_SPRAY_SOUND_VOLUME, 0.0, 1.0);
        ANIMATE_SPRAY_CAN = client.comment("Press the spray can's nozzle down while spraying, and shake the can in first person when you start after a pause and when it runs dry.").translation(key + "animateSprayCan")
                .define("animateSprayCan", true);
        SHOW_PAINT_METER = client.comment("Show a paint meter on paint tools, palettes and buckets in slots (bar length = paint left, colored like the paint).")
                .translation(key + "showPaintMeter").define("showPaintMeter", true);
        PAINTED_PARTICLES = client.comment("Particles from breaking or mining a painted block take the paint's color (glow paint's particles glow).")
                .translation(key + "paintedParticles").define("paintedParticles", true);
        ANIMATE_PAINT_GUN = client.comment("Raise the arm to aim while firing the paint gun (third person), and kick back on each shot or tremble with Spray (first person).").translation(key + "animatePaintGun")
                .define("animatePaintGun", true);
        ANIMATE_SCRUBBING_SPONGE = client.comment("Move the Scrubbing Sponge up and down while scrubbing (first person). Turn off for less motion on screen.")
                .translation(key + "animateScrubbingSponge").define("animateScrubbingSponge", true);
        ANIMATE_BRUSH = client.comment("Dab the brush forward each time it paints (first person), and let paint drip from it after dipping.")
                .translation(key + "animateBrush").define("animateBrush", true);
        ANIMATE_PALETTE = client.comment("Hold the palette tilted toward you in the off hand, lifted while a paint tool is in the main hand, with a bump when it switches paint (first person).")
                .translation(key + "animatePalette").define("animatePalette", true);
        ANIMATE_DIPPING = client.comment("Dip a tool or palette down briefly when it is filled from a paint cauldron or bucket (first person).")
                .translation(key + "animateDipping").define("animateDipping", true);
        SHOW_SPLOTCHES = client.comment("Draw paint splotches on mobs and players.").translation(key + "showSplotches")
                .define("showSplotches", true);
        SPLOTCHES_WHERE_HIT = client.comment("Put paint splotches where the paint hit the body. Off: a random spot on the mob.")
                .translation(key + "splotchesWhereHit")
                .define("splotchesWhereHit", true);
        PAINT_BLOCK_ENTITIES = client
                .comment("Draw paint on block entities (chests, signs, beds, shulker boxes, decorated pots, bells).",
                        "Turn off if another mod that changes block-entity rendering conflicts.")
                .translation(key + "paintBlockEntities")
                .define("paintBlockEntities", true);
        CLIENT_SPEC = client.build();

        ModConfigSpec.Builder server = new ModConfigSpec.Builder();
        PAINT_REVEALS_INVISIBLE = server.comment("Paint on invisible mobs and players stays visible (they stay invisible otherwise).",
                        "PvP servers may want this off, so one paint shot doesn't give away an invisibility potion.")
                .translation(key + "paintRevealsInvisible").define("paintRevealsInvisible", true);
        PAINT_REVEALS_INVISIBLE_TO_MOBS = server.comment("Mobs see painted invisible mobs and players as if they weren't invisible. The effect stays, and their body still",
                        "doesn't show; only mob sight changes, until the paint fades or washes off. Sneaking and mob heads still count as usual.")
                .translation(key + "paintRevealsInvisibleToMobs").define("paintRevealsInvisibleToMobs", true);
        SERVER_SPEC = server.build();
    }

    private PaintConfig() {}

    /** A config file was loaded ({@code reloading} false) or changed while the game runs (true). */
    public static void apply(IConfigSpec spec, boolean reloading) {
        if (spec == COMMON_SPEC) {
            PaintSettings.strokesPerDip = STROKES_PER_DIP.get();
            PaintSettings.dipCooldownTicks = DIP_COOLDOWN_TICKS.get();
            PaintSettings.vanillaWetSpongeScrubs = VANILLA_WET_SPONGE_SCRUBS.get();
            PaintSettings.debugDyeClicks = DEBUG_DYE_CLICKS.get();
            PaintSettings.detailBrushEnabled = DETAIL_BRUSH_ENABLED.get();
            PaintSettings.detailBrushStrokesPerDip = DETAIL_BRUSH_STROKES_PER_DIP.get();
            PaintSettings.rollerEnabled = ROLLER_ENABLED.get();
            PaintSettings.rollerStrokesPerDip = ROLLER_STROKES_PER_DIP.get();
            PaintSettings.rollerRadius = ROLLER_RADIUS.get();
            PaintSettings.rollerBonusReach = ROLLER_BONUS_REACH.get();
            PaintSettings.sprayCanEnabled = SPRAY_CAN_ENABLED.get();
            PaintSettings.sprayShotsPerFill = SPRAY_SHOTS_PER_FILL.get();
            PaintSettings.sprayInterval = SPRAY_INTERVAL.get();
            PaintSettings.rollerInterval = ROLLER_INTERVAL.get();
            PaintSettings.paintBucketEnabled = PAINT_BUCKET_ENABLED.get();
            PaintSettings.entityPaintEnabled = ENTITY_PAINT_ENABLED.get();
            PaintSettings.paintPlayers = PAINT_PLAYERS.get();
            PaintSettings.maxSplotches = MAX_SPLOTCHES.get();
            PaintSettings.splotchSeconds = SPLOTCH_SECONDS.get();
            PaintSettings.rainWashMultiplier = RAIN_WASH.get();
            PaintSettings.waterWashMultiplier = WATER_WASH.get();
            PaintSettings.paintGunEnabled = PAINT_GUN_ENABLED.get();
            PaintSettings.distantHorizonsPaint = DH_PAINT.get();
            PaintSettings.claimCheck = CLAIM_CHECK.get();
            PaintSettings.paintedBlockItems = PAINTED_BLOCK_ITEMS.get();
            PaintSettings.structurePaint = STRUCTURE_PAINT.get();
            PaintSettings.createPaint = CREATE_PAINT.get();
            PaintSettings.fallingBlockPaint = FALLING_BLOCK_PAINT.get();
            PaintSettings.paintOnMaps = PAINT_ON_MAPS.get();
            PaintSettings.paintedSaplingTrees = PAINTED_SAPLING_TREES.get();
            PaintSettings.sablePaint = SABLE_PAINT.get();
            PaintSettings.dhUpdateTicks = DH_UPDATE_TICKS.get();
            PaintSettings.paintGunShotsPerFill = GUN_SHOTS.get();
            PaintSettings.paintGunCooldown = GUN_COOLDOWN.get();
            PaintSettings.paintGunDamage = GUN_DAMAGE.get();
            PaintSettings.viscosityDamagePerLevel = VISCOSITY_DAMAGE.get();
            PaintSettings.paletteEnabled = PALETTE_ENABLED.get();
            PaintSettings.paletteStrokesPerSlot = PALETTE_STROKES_PER_SLOT.get();
            PaintSettings.bucketStrokesPerLevel = BUCKET_STROKES_PER_LEVEL.get();
            PaintSettings.glowPaintEnabled = GLOW_PAINT_ENABLED.get();
            PaintSettings.scrubbingSpongeEnabled = SCRUBBING_SPONGE_ENABLED.get();
            PaintSettings.scrubbingSpongeInterval = SCRUBBING_SPONGE_INTERVAL.get();
        } else if (spec == SERVER_SPEC) {
            PaintSettings.paintRevealsInvisible = PAINT_REVEALS_INVISIBLE.get();
            PaintSettings.paintRevealsInvisibleToMobs = PAINT_REVEALS_INVISIBLE_TO_MOBS.get();
        } else if (spec == CLIENT_SPEC) {
            boolean texturesChanged = PaintSettings.paintBrightness != PAINT_BRIGHTNESS.get();
            PaintSettings.paintBrightness = PAINT_BRIGHTNESS.get();
            PaintSettings.animateRoller = ANIMATE_ROLLER.get();
            PaintSettings.showSplotches = SHOW_SPLOTCHES.get();
            PaintSettings.splotchesWhereHit = SPLOTCHES_WHERE_HIT.get();
            PaintSettings.animateSprayCan = ANIMATE_SPRAY_CAN.get();
            PaintSettings.animatePaintGun = ANIMATE_PAINT_GUN.get();
            PaintSettings.animateScrubbingSponge = ANIMATE_SCRUBBING_SPONGE.get();
            PaintSettings.animateBrush = ANIMATE_BRUSH.get();
            PaintSettings.animatePalette = ANIMATE_PALETTE.get();
            PaintSettings.animateDipping = ANIMATE_DIPPING.get();
            PaintSettings.showPaintMeter = SHOW_PAINT_METER.get();
            PaintSettings.paintedParticles = PAINTED_PARTICLES.get();
            PaintSettings.spraySoundVolume = SPRAY_SOUND_VOLUME.get();
            PaintSettings.paintBlockEntities = PAINT_BLOCK_ENTITIES.get();
            // Brightness is baked into the paintable textures, so rebuild them right away.
            if (reloading && texturesChanged) PaintSettings.onTextureSettingsChanged.run();
        }
    }
}
