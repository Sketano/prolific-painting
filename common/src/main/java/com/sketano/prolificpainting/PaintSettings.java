package com.sketano.prolificpainting;

/**
 * Current config values, readable from shared code. Each loader reads its own config files and
 * copies the values here whenever the config loads or changes. Defaults and ranges live here so
 * both loaders use the same ones.
 */
public final class PaintSettings {
    // --- Server/common: gameplay ---
    public static final int DEFAULT_STROKES_PER_DIP = 64, MIN_STROKES_PER_DIP = 1, MAX_STROKES_PER_DIP = 4096;
    /** Blocks one dip of a brush can paint. */
    public static volatile int strokesPerDip = DEFAULT_STROKES_PER_DIP;

    public static final int DEFAULT_DIP_COOLDOWN_TICKS = 10, MAX_DIP_COOLDOWN_TICKS = 100;
    /** Ticks a tool can't paint after being dipped, so a held click doesn't paint the setup around the cauldron. 0 = off. */
    public static volatile int dipCooldownTicks = DEFAULT_DIP_COOLDOWN_TICKS;

    public static final boolean DEFAULT_VANILLA_WET_SPONGE_SCRUBS = true;
    /** Whether vanilla's wet sponge scrubs paint off blocks (it never wears out). */
    public static volatile boolean vanillaWetSpongeScrubs = DEFAULT_VANILLA_WET_SPONGE_SCRUBS;

    // --- Server/common: tools ---
    public static final boolean DEFAULT_TOOL_ENABLED = true;
    /** Each tool can be turned off. Off = the item still exists (so worlds load) but does nothing. */
    public static volatile boolean rollerEnabled = DEFAULT_TOOL_ENABLED;
    public static volatile boolean sprayCanEnabled = DEFAULT_TOOL_ENABLED;
    public static volatile boolean paletteEnabled = DEFAULT_TOOL_ENABLED;
    public static volatile boolean glowPaintEnabled = DEFAULT_TOOL_ENABLED;
    public static volatile boolean paintBucketEnabled = DEFAULT_TOOL_ENABLED;
    public static volatile boolean scrubbingSpongeEnabled = DEFAULT_TOOL_ENABLED;

    public static final int DEFAULT_SCRUBBING_SPONGE_INTERVAL = 4;
    /** While the Scrubbing Sponge is held down: ticks between scrubs (one block or mob each). */
    public static volatile int scrubbingSpongeInterval = DEFAULT_SCRUBBING_SPONGE_INTERVAL;

    public static volatile boolean detailBrushEnabled = DEFAULT_TOOL_ENABLED;
    /** Block faces one dip of a Detail Brush can paint. */
    public static volatile int detailBrushStrokesPerDip = DEFAULT_STROKES_PER_DIP;

    public static final int DEFAULT_ROLLER_STROKES_PER_DIP = 192;
    /** Blocks one dip of a roller can paint. */
    public static volatile int rollerStrokesPerDip = DEFAULT_ROLLER_STROKES_PER_DIP;

    public static final double DEFAULT_ROLLER_BONUS_REACH = 2.0, MIN_ROLLER_BONUS_REACH = 0.0, MAX_ROLLER_BONUS_REACH = 8.0;
    /** How much further than normal a roller reaches, in blocks. */
    public static volatile double rollerBonusReach = DEFAULT_ROLLER_BONUS_REACH;

    public static final int DEFAULT_ROLLER_RADIUS = 1, MIN_ROLLER_RADIUS = 0, MAX_ROLLER_RADIUS = 3;
    /** Patch size: 1 = 3×3, 2 = 5×5, 0 = single block. */
    public static volatile int rollerRadius = DEFAULT_ROLLER_RADIUS;

    public static final int DEFAULT_SPRAY_SHOTS_PER_FILL = 64;
    /** Shots one fill of a spray can holds. */
    public static volatile int sprayShotsPerFill = DEFAULT_SPRAY_SHOTS_PER_FILL;

    public static final int DEFAULT_SPRAY_INTERVAL = 2, MIN_TOOL_INTERVAL = 1, MAX_TOOL_INTERVAL = 40;
    /** While the spray can is held down: ticks between blobs (20 ticks = 1 second). */
    public static volatile int sprayInterval = DEFAULT_SPRAY_INTERVAL;

    public static final int DEFAULT_ROLLER_INTERVAL = 1;
    /** While the roller is held down: ticks between paint passes. */
    public static volatile int rollerInterval = DEFAULT_ROLLER_INTERVAL;

    public static final int PAINT_BUCKET_CAPACITY = 12;
    /** Cauldron levels a paint bucket holds (one level = one dip). Fixed: it's part of the block state. */

    public static final int DEFAULT_BUCKET_STROKES_PER_LEVEL = 64;
    /** Strokes (or shots) one bucket level gives a tool painting straight from a bucket in the other hand. */
    public static volatile int bucketStrokesPerLevel = DEFAULT_BUCKET_STROKES_PER_LEVEL;

    public static final int DEFAULT_PALETTE_STROKES_PER_SLOT = 64;
    /** Blocks one palette slot holds after a dip. */
    public static volatile int paletteStrokesPerSlot = DEFAULT_PALETTE_STROKES_PER_SLOT;

    // --- Server/common: painting entities ---
    public static volatile boolean entityPaintEnabled = DEFAULT_TOOL_ENABLED;
    /** Whether players can be splotched (PvP servers may want this off). */
    public static volatile boolean paintPlayers = true;
    public static final int DEFAULT_MAX_SPLOTCHES = 32, MIN_MAX_SPLOTCHES = 1, MAX_MAX_SPLOTCHES = 48; // leaves room under Splotch.VARIANTS (64) for paint that's fading out
    public static volatile int maxSplotches = DEFAULT_MAX_SPLOTCHES;
    public static final int DEFAULT_SPLOTCH_SECONDS = 90, MIN_SPLOTCH_SECONDS = 5, MAX_SPLOTCH_SECONDS = 3600;
    /** How long a splotch lasts in dry weather. */
    public static volatile int splotchSeconds = DEFAULT_SPLOTCH_SECONDS;
    public static final int DEFAULT_RAIN_WASH = 3, DEFAULT_WATER_WASH = 12, MIN_WASH = 1, MAX_WASH = 100;
    /** How many times faster paint wears off in rain / in water. */
    public static volatile int rainWashMultiplier = DEFAULT_RAIN_WASH;
    public static volatile int waterWashMultiplier = DEFAULT_WATER_WASH;

    // --- Server/common: paint gun ---
    public static volatile boolean paintGunEnabled = DEFAULT_TOOL_ENABLED;

    // --- Painted blocks as items ---
    /** Silk Touch drops painted blocks painted, and placing a painted block item paints it. */
    public static volatile boolean paintedBlockItems = true;

    /** Structure blocks and /place save paint into structures, and placing them (also worldgen) re-applies it. */
    public static volatile boolean structurePaint = true;

    // --- Moving blocks (optional mods) ---
    /** Paint moves with Create contraptions and comes back when they stop. */
    public static volatile boolean createPaint = true;
    /** Falling blocks (sand, gravel, anvils) keep their paint while falling and land painted. */
    public static volatile boolean fallingBlockPaint = true;
    /** Painted blocks show their paint's color on maps. */
    public static volatile boolean paintOnMaps = true;
    /** Paint stays visible on invisible mobs and players (server config, synced to clients). */
    public static volatile boolean paintRevealsInvisible = true;
    /** Mobs see painted invisible mobs and players as if they weren't invisible (server config). */
    public static volatile boolean paintRevealsInvisibleToMobs = true;
    /** A painted sapling (fungus, mushroom...) grows into a painted tree. */
    public static volatile boolean paintedSaplingTrees = true;
    /** Paint moves with blocks turned into Sable sub-levels. */
    public static volatile boolean sablePaint = true;

    // --- Protection ---
    /** Roller asks claim mods before painting each block (via a block-place event). */
    public static volatile boolean claimCheck = true;

    // --- Client: animation ---
    /** The spray can's nozzle presses down while spraying; first-person rattle and sputter shakes. */
    public static volatile boolean animateSprayCan = true;
    /** Third-person aiming pose while firing the paint gun; first-person recoil and Spray tremble. */
    public static volatile boolean animatePaintGun = true;
    /** First-person up-and-down scrubbing motion of the Scrubbing Sponge. */
    public static volatile boolean animateScrubbingSponge = true;
    /** First-person brush dab on each stroke, and the paint drip after dipping a brush. */
    public static volatile boolean animateBrush = true;
    /** First-person palette pose in the off hand: tilted toward you, lifts while a tool is in the main hand, bumps on slot switch. */
    public static volatile boolean animatePalette = true;
    /** First-person dip of a tool or palette when it's filled from a paint cauldron or bucket. */
    public static volatile boolean animateDipping = true;
    /** Paint meter: a bar on paint tools in slots showing how much paint is left. */
    public static volatile boolean showPaintMeter = true;
    /** Break and mining particles of painted blocks wear the paint (glow paint's glow). */
    public static volatile boolean paintedParticles = true;

    // --- Client: sound ---
    /** Volume of the spray can's hiss, on top of the Players volume slider. */
    public static final double DEFAULT_SPRAY_SOUND_VOLUME = 1.0;
    public static volatile double spraySoundVolume = DEFAULT_SPRAY_SOUND_VOLUME;

    // --- Distant Horizons (only used when DH is installed) ---
    /** Painted blocks show their paint in DH's distant terrain. */
    public static volatile boolean distantHorizonsPaint = true;
    /** How often changed paint is handed to DH for a rebuild. DH debounces its own queue too. */
    public static final int DEFAULT_DH_UPDATE_TICKS = 20, MIN_DH_UPDATE_TICKS = 5, MAX_DH_UPDATE_TICKS = 200;
    public static volatile int dhUpdateTicks = DEFAULT_DH_UPDATE_TICKS;
    public static final int DEFAULT_GUN_SHOTS_PER_FILL = 128;
    public static volatile int paintGunShotsPerFill = DEFAULT_GUN_SHOTS_PER_FILL;
    public static final int DEFAULT_GUN_COOLDOWN = 10;
    /** Ticks between paint gun shots while held (Spray enchantment: every tick). */
    public static volatile int paintGunCooldown = DEFAULT_GUN_COOLDOWN;
    public static final double DEFAULT_GUN_DAMAGE = 1.0, MIN_GUN_DAMAGE = 0.0, MAX_GUN_DAMAGE = 20.0;
    public static volatile double paintGunDamage = DEFAULT_GUN_DAMAGE;
    public static final double DEFAULT_VISCOSITY_DAMAGE = 1.0;
    /** Extra damage per level of Viscosity. */
    public static volatile double viscosityDamagePerLevel = DEFAULT_VISCOSITY_DAMAGE;

    // --- Server/common: testing ---
    public static final boolean DEFAULT_DEBUG_DYE_CLICKS = false;
    /** Test shortcut: sneak + use a dye on a block paints it directly, without a brush. */
    public static volatile boolean debugDyeClicks = DEFAULT_DEBUG_DYE_CLICKS;

    // --- Client: visuals ---
    public static final double DEFAULT_PAINT_BRIGHTNESS = 0.80, MIN_PAINT_BRIGHTNESS = 0.30, MAX_PAINT_BRIGHTNESS = 1.00;
    /** Average brightness of painted textures. Higher = purer, brighter paint. */
    public static volatile double paintBrightness = DEFAULT_PAINT_BRIGHTNESS;

    public static final boolean DEFAULT_ANIMATE_ROLLER = true;
    /** Spin the roller's paint cylinder while rolling, and its first-person push. Off for players who prefer less motion. */
    public static volatile boolean animateRoller = DEFAULT_ANIMATE_ROLLER;

    public static volatile boolean showSplotches = true;
    /** Put splotches where the paint hit the body (off: a random spot, like before). */
    public static volatile boolean splotchesWhereHit = true;
    /** Client: draw painted block entities (chests, signs, beds...) painted. */
    public static volatile boolean paintBlockEntities = true;

    /**
     * Set by the client. Called when a setting that's baked into textures changes, so the
     * textures can be rebuilt. Does nothing on a dedicated server.
     */
    public static volatile Runnable onTextureSettingsChanged = () -> {};

    private PaintSettings() {}
}
