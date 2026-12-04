package com.sketano.prolificpainting.splotch.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.client.texture.PaintableTextureSource;
import com.sketano.prolificpainting.splotch.Splotch;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/**
 * What splotches are made of: a brightened grayscale copy of each mob skin (same "Color" blend as
 * painted blocks) and blob shapes cut on the skin's own pixel grid, so one paint pixel is always one
 * skin pixel (no mixels), whatever the skin's resolution. {@link SplotchCanvas} stamps the blobs,
 * tinted, into one paint layer per mob.
 *
 * <p>Made lazily (only for skins that actually have paint on screen) and freed when unused for a
 * while. Render thread only.
 */
public final class SplotchTextures {
    /** Freed if not used for this long. */
    private static final long UNUSED_MS = 60_000;
    private static final long SWEEP_EVERY_MS = 10_000;
    /** Main blob radius on a 64-pixel skin, in pixels. Scales with the skin size. */
    private static final float MIN_RADIUS = 4.0f, MAX_RADIUS = 7.0f;
    private static final int MIN_DROPS = 2, MAX_DROPS = 4;
    /** Placed blob shapes kept per skin; beyond this the cache starts over (they're cheap to remake). */
    private static final int MAX_SHAPES_PER_SKIN = 512;

    private static final Map<ResourceLocation, Entry> CACHE = new HashMap<>();
    private static long lastSweep;

    private SplotchTextures() {}

    private static final class Entry {
        /** Blob shapes at the fixed random spots, by variant. */
        final int[][] variants = new int[Splotch.VARIANTS][];
        /** Blob shapes placed where paint hit, by placement key. */
        final Map<String, int[]> placed = new HashMap<>();
        /** Paintable copy of the skin. Null if the skin couldn't be read. */
        @Nullable NativeImage paintable;
        @Nullable IntArrayList visible;
        long lastUsed;
        boolean failed;
    }

    @Nullable
    private static Entry entry(ResourceLocation skin) {
        RenderSystem.assertOnRenderThread();
        Entry entry = CACHE.computeIfAbsent(skin, SplotchTextures::load);
        entry.lastUsed = Util.getMillis();
        return entry.failed ? null : entry;
    }

    /** The paintable (gray) copy of the skin, or null if it can't be read. Don't close it. */
    @Nullable
    public static NativeImage paintable(ResourceLocation skin) {
        Entry entry = entry(skin);
        return entry == null ? null : entry.paintable;
    }

    /** Skin size in pixels {width, height}, or null if the skin can't be read. */
    @Nullable
    public static int[] size(ResourceLocation skin) {
        Entry entry = entry(skin);
        return entry == null ? null : new int[]{entry.paintable.getWidth(), entry.paintable.getHeight()};
    }

    /** Whether the skin has a visible pixel there (false for see-through parts, like empty outer layers). */
    public static boolean opaque(ResourceLocation skin, int x, int y) {
        Entry entry = CACHE.get(skin);
        if (entry == null || entry.failed) return false;
        NativeImage image = entry.paintable;
        if (x < 0 || y < 0 || x >= image.getWidth() || y >= image.getHeight()) return false;
        return (image.getPixelRGBA(x, y) >>> 24) != 0;
    }

    /**
     * Blob centered on skin pixel (x, y), only covering the given skin areas (pixel bounds x0, y0,
     * x1, y1 in groups of four), shaped by {@code variant}: the skin pixels it covers (y * width + x).
     */
    @Nullable
    public static int[] placedShape(ResourceLocation skin, int x, int y, int variant, int[] areas) {
        Entry entry = entry(skin);
        if (entry == null) return null;
        String key = x + "_" + y + "_" + Math.floorMod(variant, Splotch.VARIANTS) + "_" + java.util.Arrays.hashCode(areas);
        int[] shape = entry.placed.get(key);
        if (shape == null) {
            if (entry.placed.size() >= MAX_SHAPES_PER_SKIN) entry.placed.clear();
            shape = blob(skin, entry.paintable, x, y, variant, areas);
            entry.placed.put(key, shape);
        }
        return shape;
    }

    /** Blob at the variant's fixed random spot on the skin (splotches without a hit point). */
    @Nullable
    public static int[] randomShape(ResourceLocation skin, int variant) {
        Entry entry = entry(skin);
        if (entry == null) return null;
        int v = Math.floorMod(variant, Splotch.VARIANTS);
        if (entry.variants[v] == null) {
            NativeImage paintable = entry.paintable;
            int w = paintable.getWidth();
            if (entry.visible == null) {
                // Blob centers are picked among visible pixels so splotches don't land on unused skin areas.
                entry.visible = new IntArrayList();
                for (int y = 0; y < paintable.getHeight(); y++) {
                    for (int x = 0; x < w; x++) {
                        if ((paintable.getPixelRGBA(x, y) >>> 24) != 0) entry.visible.add(y * w + x);
                    }
                }
            }
            if (entry.visible.isEmpty()) {
                entry.variants[v] = new int[0];
            } else {
                int center = entry.visible.getInt(RandomSource.create(skin.hashCode() * 31L + v).nextInt(entry.visible.size()));
                entry.variants[v] = blob(skin, paintable, center % w, center / w, v, null);
            }
        }
        return entry.variants[v];
    }

    /** Called every client tick: frees skins nobody painted lately. */
    public static void tick() {
        long now = Util.getMillis();
        if (now - lastSweep < SWEEP_EVERY_MS) return;
        lastSweep = now;
        Iterator<Map.Entry<ResourceLocation, Entry>> it = CACHE.entrySet().iterator();
        while (it.hasNext()) {
            Entry entry = it.next().getValue();
            if (now - entry.lastUsed > UNUSED_MS) {
                free(entry);
                it.remove();
            }
        }
    }

    /** Resource reload, paint brightness change or disconnect. */
    public static void clear() {
        RenderSystem.recordRenderCall(() -> {
            CACHE.values().forEach(SplotchTextures::free);
            CACHE.clear();
            SplotchCanvas.clear();
        });
    }

    private static void free(Entry entry) {
        if (entry.paintable != null) entry.paintable.close();
    }

    private static Entry load(ResourceLocation skin) {
        Entry entry = new Entry();
        NativeImage image = read(skin);
        if (image == null) {
            entry.failed = true;
            return entry;
        }
        float target = (float) Mth.clamp(PaintSettings.paintBrightness, PaintSettings.MIN_PAINT_BRIGHTNESS, PaintSettings.MAX_PAINT_BRIGHTNESS);
        PaintableTextureSource.makePaintableKeepHighlights(image, target);
        entry.paintable = image;
        return entry;
    }

    /**
     * Reads the skin from resources, or from the GPU for textures that aren't resource files
     * (downloaded player skins, textures other mods generate).
     */
    @Nullable
    private static NativeImage read(ResourceLocation skin) {
        Minecraft mc = Minecraft.getInstance();
        Optional<Resource> resource = mc.getResourceManager().getResource(skin);
        if (resource.isPresent()) {
            try (InputStream in = resource.get().open()) {
                return NativeImage.read(in);
            } catch (Exception e) {
                ProlificPainting.LOGGER.debug("Couldn't read {} for splotches, trying the GPU copy", skin, e);
            }
        }
        try {
            AbstractTexture texture = mc.getTextureManager().getTexture(skin);
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GlStateManager._bindTexture(texture.getId());
            int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w <= 0 || h <= 0 || w > 4096 || h > 4096) return null;
            NativeImage image = new NativeImage(w, h, false);
            image.downloadTexture(0, false);
            return image;
        } catch (Exception e) {
            ProlificPainting.LOGGER.warn("Couldn't read {} for paint splotches; that mob won't show them.", skin, e);
            return null;
        }
    }

    /**
     * One blob (a main splat plus a few drops) around skin pixel (cx, cy), shaped by {@code variant}:
     * the covered visible skin pixels. With {@code areas}, only pixels inside those skin areas.
     */
    private static int[] blob(ResourceLocation skin, NativeImage paintable, int cx, int cy, int variant, @Nullable int[] areas) {
        int w = paintable.getWidth(), h = paintable.getHeight();
        IntOpenHashSet out = new IntOpenHashSet();
        RandomSource random = RandomSource.create(skin.hashCode() * 31L + variant * 7919L + 1);
        float scale = Math.max(1f, Math.min(w, h) / 64f);
        float radius = Mth.randomBetween(random, MIN_RADIUS, MAX_RADIUS) * scale;
        float px = cx + 0.5f, py = cy + 0.5f;
        // Main splat: a few overlapping circles around the center, for an uneven edge.
        int lobes = 3 + random.nextInt(3);
        for (int i = 0; i < lobes; i++) {
            float a = random.nextFloat() * Mth.TWO_PI;
            float d = radius * 0.5f * random.nextFloat();
            stamp(paintable, out, px + Mth.cos(a) * d, py + Mth.sin(a) * d, radius * Mth.randomBetween(random, 0.6f, 1.0f), areas);
        }
        // Drops flung out around it.
        int drops = MIN_DROPS + random.nextInt(MAX_DROPS - MIN_DROPS + 1);
        for (int i = 0; i < drops; i++) {
            float a = random.nextFloat() * Mth.TWO_PI;
            float d = radius * Mth.randomBetween(random, 1.4f, 2.2f);
            stamp(paintable, out, px + Mth.cos(a) * d, py + Mth.sin(a) * d, Math.max(0.8f, radius * Mth.randomBetween(random, 0.15f, 0.3f)), areas);
        }
        int[] pixels = out.toIntArray();
        java.util.Arrays.sort(pixels);
        return pixels;
    }

    private static boolean inAreas(@Nullable int[] areas, int x, int y) {
        if (areas == null) return true;
        for (int i = 0; i + 3 < areas.length; i += 4) {
            if (x >= areas[i] && y >= areas[i + 1] && x <= areas[i + 2] && y <= areas[i + 3]) return true;
        }
        return false;
    }

    /** Adds the visible skin pixels inside the circle (pixel centers). */
    private static void stamp(NativeImage paintable, IntOpenHashSet out, float cx, float cy, float r, @Nullable int[] areas) {
        int w = paintable.getWidth(), h = paintable.getHeight();
        int x0 = Math.max(0, Mth.floor(cx - r)), x1 = Math.min(w - 1, Mth.ceil(cx + r));
        int y0 = Math.max(0, Mth.floor(cy - r)), y1 = Math.min(h - 1, Mth.ceil(cy + r));
        float r2 = r * r;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                float dx = x + 0.5f - cx, dy = y + 0.5f - cy;
                if (dx * dx + dy * dy <= r2 && inAreas(areas, x, y) && (paintable.getPixelRGBA(x, y) >>> 24) != 0) out.add(y * w + x);
            }
        }
    }
}
