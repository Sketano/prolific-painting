package com.sketano.prolificpainting.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.util.Mth;

/**
 * Adds a "paintable" copy of every block texture to the block atlas: grayscale, then brightened so
 * its average brightness matches the config. Painted blocks draw this copy tinted with the paint
 * color, which looks like Blockbench's "Color" blend instead of a muddy multiply.
 *
 * Works from whatever textures are loaded, so resource packs are respected. Cost: a second copy of
 * every block texture in video memory. Animated textures stay animated.
 */
public record PaintableTextureSource(String directory) implements SpriteSource {
    public static final MapCodec<PaintableTextureSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.optionalFieldOf("directory", "block").forGetter(PaintableTextureSource::directory)
    ).apply(i, PaintableTextureSource::new));
    /**
     * Original sprite ids that got a paintable copy, per texture directory ("block", "entity/chest"...).
     * Block-entity painting uses this to pair each sprite with its copy after an atlas is built.
     */
    public static final Map<String, Set<ResourceLocation>> COPIED = new ConcurrentHashMap<>();
    public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
    /** Registry name of this source type; referenced from assets/minecraft/atlases/blocks.json. */
    public static final ResourceLocation TYPE_ID = ProlificPainting.id("paintable_textures");

    /** Very dark textures (obsidian) would otherwise be stretched into noise. */
    private static final float MAX_BRIGHTEN = 4.0f;


    /** "minecraft:block/bricks" → "prolificpainting:paintable/minecraft/block/bricks" */
    public static ResourceLocation paintableId(ResourceLocation spriteId) {
        return ProlificPainting.id("paintable/" + spriteId.getNamespace() + "/" + spriteId.getPath());
    }

    @Override
    public void run(ResourceManager resourceManager, Output output) {
        float target = (float) Mth.clamp(PaintSettings.paintBrightness, PaintSettings.MIN_PAINT_BRIGHTNESS, PaintSettings.MAX_PAINT_BRIGHTNESS);
        // Which textures get copies is set per atlas in assets/minecraft/atlases/*.json ("block" for
        // blocks, "entity/chest" for chests...). Mods that keep block textures elsewhere fall back to plain tinting.
        FileToIdConverter files = new FileToIdConverter("textures/" + directory, ".png");
        Set<ResourceLocation> copied = ConcurrentHashMap.newKeySet();
        COPIED.put(directory, copied);
        Map<ResourceLocation, Resource> textures = files.listMatchingResources(resourceManager);
        for (Map.Entry<ResourceLocation, Resource> e : textures.entrySet()) {
            ResourceLocation original = files.fileToId(e.getKey());           // minecraft:bricks
            ResourceLocation spriteId = original.withPrefix(directory + "/"); // minecraft:block/bricks
            copied.add(spriteId);
            ResourceLocation paintable = paintableId(spriteId);
            Resource resource = e.getValue();
            output.add(paintable, loader -> load(paintable, resource, target));
        }
    }

    private static SpriteContents load(ResourceLocation id, Resource resource, float target) {
        try {
            ResourceMetadata metadata = resource.metadata();
            NativeImage image;
            try (InputStream in = resource.open()) {
                image = NativeImage.read(in);
            }
            AnimationMetadataSection animation = metadata.getSection(AnimationMetadataSection.SERIALIZER)
                    .orElse(AnimationMetadataSection.EMPTY);
            FrameSize frameSize = animation.calculateFrameSize(image.getWidth(), image.getHeight());
            if (image.getWidth() % frameSize.width() != 0 || image.getHeight() % frameSize.height() != 0) {
                image.close();
                return null; // vanilla logs this same problem for the original texture
            }
            makePaintable(image, target);
            return new SpriteContents(id, frameSize, image, metadata);
        } catch (IOException | RuntimeException ex) {
            ProlificPainting.LOGGER.warn("Couldn't make a paintable copy of {}; that texture will use plain tinting.", id, ex);
            return null;
        }
    }

    /** In place: grayscale, then scale so the average visible pixel lands on {@code target}. */
    public static void makePaintable(NativeImage image, float target) {
        int w = image.getWidth(), h = image.getHeight();
        double sum = 0;
        int count = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = image.getPixelRGBA(x, y); // despite the name, this is ABGR
                if ((abgr >>> 24) == 0) continue;
                sum += luminance(abgr);
                count++;
            }
        }
        if (count == 0) return;
        float mean = (float) (sum / count);
        float scale = mean <= 0.001f ? MAX_BRIGHTEN : Math.min(MAX_BRIGHTEN, target / mean);

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = image.getPixelRGBA(x, y);
                int alpha = abgr >>> 24;
                if (alpha == 0) continue;
                int g = Mth.clamp(Math.round(luminance(abgr) * scale * 255f), 0, 255);
                image.setPixelRGBA(x, y, (alpha << 24) | (g << 16) | (g << 8) | g);
            }
        }
    }

    /** Share of visible pixels allowed to reach white before brightening is held back. */
    private static final float BRIGHT_PERCENTILE = 0.95f;
    /** Above this, brightness is rolled off smoothly toward white instead of cut off. */
    private static final float KNEE = 0.9f;

    /**
     * Like {@link #makePaintable}, but keeps detail in light areas: the brightening is held back so
     * the brightest few pixels don't pass white, and what's left near white is rolled off smoothly.
     * Used for mob skins, where light clothes next to dark skin otherwise turned flat white (and
     * the paint on them looked flat). Not used for blocks yet: it would change their painted look.
     */
    public static void makePaintableKeepHighlights(NativeImage image, float target) {
        int w = image.getWidth(), h = image.getHeight();
        float[] values = new float[w * h];
        int count = 0;
        double sum = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = image.getPixelRGBA(x, y);
                if ((abgr >>> 24) == 0) continue;
                float l = luminance(abgr);
                values[count++] = l;
                sum += l;
            }
        }
        if (count == 0) return;
        float mean = (float) (sum / count);
        java.util.Arrays.sort(values, 0, count);
        float bright = values[Math.min(count - 1, (int) (count * BRIGHT_PERCENTILE))];
        float scale = mean <= 0.001f ? MAX_BRIGHTEN : Math.min(MAX_BRIGHTEN, target / mean);
        if (bright > 0.001f) scale = Math.min(scale, 1f / bright);

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = image.getPixelRGBA(x, y);
                int alpha = abgr >>> 24;
                if (alpha == 0) continue;
                float v = luminance(abgr) * scale;
                if (v > KNEE) v = KNEE + (1 - KNEE) * (1 - (float) Math.exp(-(v - KNEE) / (1 - KNEE)));
                int g = Mth.clamp(Math.round(v * 255f), 0, 255);
                image.setPixelRGBA(x, y, (alpha << 24) | (g << 16) | (g << 8) | g);
            }
        }
    }

    /** Perceived brightness, 0-1 (Rec. 601 weights, same as most image editors' desaturate). */
    public static float luminance(int abgr) {
        int r = abgr & 0xFF, g = (abgr >> 8) & 0xFF, b = (abgr >> 16) & 0xFF;
        return (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
