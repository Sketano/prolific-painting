package com.sketano.prolificpainting.splotch.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.splotch.HitSpot;
import com.sketano.prolificpainting.splotch.Splotch;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * One paint layer per painted mob: every splotch is stamped, already colored, into a skin-sized
 * texture (plus one for glow paint), and the mob's model is drawn once with it. So a mob can carry
 * lots of paint for the same cost as one splotch, and newer paint simply covers older paint.
 *
 * <p>The layer is only redrawn when something visible changes: a hit, a splotch gone, or a fading
 * splotch reaching its next opacity step. Render thread only.
 */
public final class SplotchCanvas {
    /** Opacity steps a fading splotch goes through (each step redraws the layer once). */
    private static final int ALPHA_STEPS = 32;

    private static final Int2ObjectOpenHashMap<Canvas> CANVASES = new Int2ObjectOpenHashMap<>();
    private static int nextId;

    private SplotchCanvas() {}

    private static final class Shape {
        final @Nullable HitSpot hit;
        final int[] pixels;

        Shape(@Nullable HitSpot hit, int[] pixels) {
            this.hit = hit;
            this.pixels = pixels;
        }
    }

    private static final class Canvas {
        final ResourceLocation skin;
        final int width, height;
        final NativeImage paint, glow;
        final DynamicTexture paintTexture, glowTexture;
        final ResourceLocation paintId, glowId;
        final Int2ObjectMap<Shape> shapes = new Int2ObjectOpenHashMap<>();
        long signature = Long.MIN_VALUE;
        boolean hasPaint, hasGlow;

        Canvas(ResourceLocation skin, int width, int height) {
            this.skin = skin;
            this.width = width;
            this.height = height;
            paint = new NativeImage(width, height, true);
            glow = new NativeImage(width, height, true);
            paintTexture = new DynamicTexture(paint);
            glowTexture = new DynamicTexture(glow);
            int id = nextId++;
            paintId = ProlificPainting.id("splotch_canvas/" + id);
            glowId = ProlificPainting.id("splotch_canvas/" + id + "_glow");
            var textures = Minecraft.getInstance().getTextureManager();
            textures.register(paintId, paintTexture);
            textures.register(glowId, glowTexture);
        }

        void release() {
            var textures = Minecraft.getInstance().getTextureManager();
            textures.release(paintId); // also closes the image
            textures.release(glowId);
        }
    }

    /** Draws all of the entity's paint in at most two passes (normal, glowing). */
    public static void render(LivingEntity entity, List<Splotch> splotches, ResourceLocation skin, EntityModel<?> model,
                              PoseStack pose, MultiBufferSource buffers, int light, int overlay, float partialTick) {
        NativeImage gray = SplotchTextures.paintable(skin);
        if (gray == null) return; // skin couldn't be read; logged once
        Canvas canvas = CANVASES.get(entity.getId());
        if (canvas == null || !canvas.skin.equals(skin) || canvas.width != gray.getWidth() || canvas.height != gray.getHeight()) {
            if (canvas != null) canvas.release();
            canvas = new Canvas(skin, gray.getWidth(), gray.getHeight());
            CANVASES.put(entity.getId(), canvas);
        }

        // Find each splotch's shape (placed once per hit, then remembered) and what the layer should look like.
        long signature = 17;
        for (Splotch splotch : splotches) {
            Shape shape = canvas.shapes.get(splotch.variant());
            if (shape == null || !Objects.equals(shape.hit, splotch.hit())) {
                int[] pixels = PaintSettings.splotchesWhereHit
                        ? SplotchPlacement.shape(entity, splotch, skin, model, pose, light, overlay, partialTick) : null;
                if (pixels == null && splotch.hit() != null && PaintSettings.splotchesWhereHit
                        && SplotchPlacement.pending(entity, splotch)) continue; // placed next frame (drawn in a GUI now)
                if (pixels == null) pixels = SplotchTextures.randomShape(skin, splotch.variant());
                if (pixels == null) continue;
                shape = new Shape(splotch.hit(), pixels);
                canvas.shapes.put(splotch.variant(), shape);
            }
            signature = signature * 31 + splotch.variant();
            signature = signature * 31 + splotch.color();
            signature = signature * 31 + (splotch.glow() ? 1 : 0);
            signature = signature * 31 + alphaStep(splotch);
            signature = signature * 31 + System.identityHashCode(shape.pixels);
        }
        if (signature != canvas.signature) {
            canvas.signature = signature;
            redraw(canvas, gray, splotches);
        }
        if (canvas.hasPaint) {
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(canvas.paintId)), light, overlay, -1);
        }
        if (canvas.hasGlow) {
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(canvas.glowId)), LightTexture.FULL_BRIGHT, overlay, -1);
        }
    }

    private static int alphaStep(Splotch splotch) {
        return Math.round(splotch.opacity() * (ALPHA_STEPS - 1));
    }

    /** Stamps every splotch, oldest first, so newer paint covers older paint. */
    private static void redraw(Canvas canvas, NativeImage gray, List<Splotch> splotches) {
        canvas.paint.fillRect(0, 0, canvas.width, canvas.height, 0);
        canvas.glow.fillRect(0, 0, canvas.width, canvas.height, 0);
        boolean hasPaint = false, hasGlow = false;
        for (Splotch splotch : splotches) {
            Shape shape = canvas.shapes.get(splotch.variant());
            int step = alphaStep(splotch);
            if (shape == null || step <= 0) continue;
            float alpha = step / (float) (ALPHA_STEPS - 1);
            NativeImage target = splotch.glow() ? canvas.glow : canvas.paint;
            NativeImage under = splotch.glow() ? canvas.paint : canvas.glow;
            int r = (splotch.color() >> 16) & 0xFF, g = (splotch.color() >> 8) & 0xFF, b = splotch.color() & 0xFF;
            for (int index : shape.pixels) {
                int x = index % canvas.width, y = index / canvas.width;
                int src = gray.getPixelRGBA(x, y); // ABGR, gray: all channels equal
                float a = alpha * ((src >>> 24) / 255f);
                if (a <= 0f) continue;
                int shade = src & 0xFF;
                blend(target, x, y, r * shade / 255, g * shade / 255, b * shade / 255, a);
                cover(under, x, y, a); // glow under normal paint (or the reverse) is covered too
            }
            if (splotch.glow()) hasGlow = true; else hasPaint = true;
        }
        canvas.hasPaint = hasPaint;
        canvas.hasGlow = hasGlow;
        if (hasPaint) canvas.paintTexture.upload();
        if (hasGlow) canvas.glowTexture.upload();
    }

    /** Paints (r, g, b) with opacity a over what's there ("over" compositing). */
    private static void blend(NativeImage image, int x, int y, int r, int g, int b, float a) {
        int dst = image.getPixelRGBA(x, y);
        float da = (dst >>> 24) / 255f;
        float outA = a + da * (1 - a);
        if (outA <= 0f) return;
        float keep = da * (1 - a);
        int or = Math.round((r * a + (dst & 0xFF) * keep) / outA);
        int og = Math.round((g * a + ((dst >> 8) & 0xFF) * keep) / outA);
        int ob = Math.round((b * a + ((dst >> 16) & 0xFF) * keep) / outA);
        image.setPixelRGBA(x, y, (Math.round(outA * 255) << 24) | (ob << 16) | (og << 8) | or);
    }

    private static void cover(NativeImage image, int x, int y, float a) {
        int dst = image.getPixelRGBA(x, y);
        int da = dst >>> 24;
        if (da == 0) return;
        image.setPixelRGBA(x, y, (Math.round(da * (1 - a)) << 24) | (dst & 0xFFFFFF));
    }

    /** The entity is gone or lost all its paint. */
    public static void forget(int entityId) {
        Canvas canvas = CANVASES.remove(entityId);
        if (canvas != null) canvas.release();
    }

    public static void clear() {
        CANVASES.values().forEach(Canvas::release);
        CANVASES.clear();
    }
}
