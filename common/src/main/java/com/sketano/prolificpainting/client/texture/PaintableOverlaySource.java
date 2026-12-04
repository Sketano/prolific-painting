package com.sketano.prolificpainting.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.util.Mth;

/**
 * Builds a paintable overlay for an item: the part of {@code texture} covered by {@code mask},
 * turned grayscale and brightened. Tinted with the paint color, it looks like the artist's
 * "Color" blend layer (the paint takes on the original's shading) instead of a flat color.
 *
 * Used for the brush tip: texture = the brush (whatever resource pack is active), mask = Sketano's
 * white tip shape. Declared in assets/minecraft/atlases/blocks.json, so more overlays (paint
 * bucket, paint gun...) are just another entry there.
 */
public record PaintableOverlaySource(ResourceLocation texture, ResourceLocation mask, ResourceLocation sprite) implements SpriteSource {
    public static final MapCodec<PaintableOverlaySource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("texture").forGetter(PaintableOverlaySource::texture),
            ResourceLocation.CODEC.fieldOf("mask").forGetter(PaintableOverlaySource::mask),
            ResourceLocation.CODEC.fieldOf("sprite").forGetter(PaintableOverlaySource::sprite)
    ).apply(i, PaintableOverlaySource::new));
    public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
    public static final ResourceLocation TYPE_ID = ProlificPainting.id("paintable_overlay");

    @Override
    public void run(ResourceManager resources, Output output) {
        Optional<Resource> base = resources.getResource(texture.withPath(p -> "textures/" + p + ".png"));
        Optional<Resource> maskFile = resources.getResource(mask.withPath(p -> "textures/" + p + ".png"));
        if (base.isEmpty() || maskFile.isEmpty()) {
            ProlificPainting.LOGGER.warn("Paintable overlay {}: missing {} or {}", sprite, texture, mask);
            return;
        }
        float target = (float) Mth.clamp(PaintSettings.paintBrightness, PaintSettings.MIN_PAINT_BRIGHTNESS, PaintSettings.MAX_PAINT_BRIGHTNESS);
        output.add(sprite, loader -> build(base.get(), maskFile.get(), target));
    }

    private SpriteContents build(Resource baseFile, Resource maskFile, float target) {
        try (InputStream baseIn = baseFile.open(); InputStream maskIn = maskFile.open();
             NativeImage baseImage = NativeImage.read(baseIn); NativeImage maskImage = NativeImage.read(maskIn)) {
            int w = maskImage.getWidth(), h = maskImage.getHeight();
            NativeImage out = new NativeImage(w, h, true);
            // Resource packs may use a bigger brush texture than the mask: sample it to the mask's size.
            float sx = baseImage.getWidth() / (float) w, sy = baseImage.getHeight() / (float) h;

            double sum = 0;
            int count = 0;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int basePx = baseImage.getPixelRGBA((int) (x * sx), (int) (y * sy));
                    if ((maskImage.getPixelRGBA(x, y) >>> 24) == 0 || (basePx >>> 24) == 0) continue;
                    sum += PaintableTextureSource.luminance(basePx);
                    count++;
                }
            }
            float scale = count == 0 ? 1f : Math.min(4f, target / (float) Math.max(0.001, sum / count));
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int basePx = baseImage.getPixelRGBA((int) (x * sx), (int) (y * sy));
                    int alpha = basePx >>> 24;
                    if ((maskImage.getPixelRGBA(x, y) >>> 24) == 0 || alpha == 0) {
                        out.setPixelRGBA(x, y, 0);
                        continue;
                    }
                    int g = Mth.clamp(Math.round(PaintableTextureSource.luminance(basePx) * scale * 255f), 0, 255);
                    out.setPixelRGBA(x, y, (alpha << 24) | (g << 16) | (g << 8) | g);
                }
            }
            return new SpriteContents(sprite, new FrameSize(w, h), out, ResourceMetadata.EMPTY);
        } catch (IOException | RuntimeException ex) {
            ProlificPainting.LOGGER.warn("Couldn't build paintable overlay {}", sprite, ex);
            return null;
        }
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
