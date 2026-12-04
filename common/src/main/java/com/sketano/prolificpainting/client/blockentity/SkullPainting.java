package com.sketano.prolificpainting.client.blockentity;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.platform.Services;
import com.sketano.prolificpainting.splotch.client.SplotchTextures;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Paints mob and player heads placed in the world (GitHub #3, Sketano Dec 4: painted heads looked
 * unpainted).
 *
 * Heads are drawn with their mob's own skin texture, which is a separate image, not a sprite in an
 * atlas, so {@link BlockEntityPainting}'s sprite swap can't find a paintable copy. Instead, a
 * painted head is drawn with a grayscale copy of that skin (the same copy and "Color" blend paint
 * splotches use on mobs, see {@link SplotchTextures}), tinted with the paint.
 *
 * One gray copy per skin, shared by every head that uses it, freed after a minute unused. Made
 * lazily, only for skins on painted heads. Heads whose skin can't be read stay unpainted.
 * Render thread only.
 */
public final class SkullPainting {
    private SkullPainting() {}

    /** Freed if not drawn for this long. */
    private static final long UNUSED_MS = 60_000;
    private static final long SWEEP_EVERY_MS = 10_000;
    /** No sprite swap: the whole render type is swapped instead; the consumer only tints. */
    private static final SpriteIndex NO_SPRITES = new SpriteIndex(List.of());

    private static final Map<ResourceLocation, Gray> GRAY = new HashMap<>();
    private static long lastSweep;

    /** A registered gray copy of a skin. {@code id} is null if the skin couldn't be read. */
    private record Gray(@Nullable ResourceLocation id, long[] lastUsed) {}

    /** Wraps the buffers for one painted head; returns them unchanged if it can't be painted. */
    static MultiBufferSource wrap(SkullBlockEntity head, PaintEntry paint, MultiBufferSource buffers) {
        if (!(head.getBlockState().getBlock() instanceof AbstractSkullBlock block)) return buffers;
        SkullBlock.Type type = block.getType();
        ResolvableProfile profile = head.getOwnerProfile();
        boolean playerSkin = type == SkullBlock.Types.PLAYER && profile != null;
        ResourceLocation skin = playerSkin
                ? Minecraft.getInstance().getSkinManager().getInsecureSkin(profile.gameProfile()).texture()
                : Services.PLATFORM.skullTexture(type);
        if (skin == null) return buffers; // a modded head type we can't look up
        ResourceLocation gray = gray(skin);
        if (gray == null) return buffers;
        // Same render type choice as vanilla's head renderer, on the gray copy.
        RenderType original = SkullBlockRenderer.getRenderType(type, profile);
        RenderType painted = playerSkin ? RenderType.entityTranslucent(gray) : RenderType.entityCutoutNoCullZOffset(gray);
        return renderType -> renderType == original
                ? new PaintingVertexConsumer(buffers.getBuffer(painted), NO_SPRITES, paint.color(), paint.glow())
                : buffers.getBuffer(renderType);
    }

    @Nullable
    private static ResourceLocation gray(ResourceLocation skin) {
        RenderSystem.assertOnRenderThread();
        Gray entry = GRAY.computeIfAbsent(skin, SkullPainting::make);
        entry.lastUsed()[0] = Util.getMillis();
        return entry.id();
    }

    private static Gray make(ResourceLocation skin) {
        long[] now = {Util.getMillis()};
        NativeImage source = SplotchTextures.paintable(skin); // shared, don't close
        if (source == null) return new Gray(null, now);
        NativeImage copy = new NativeImage(source.getWidth(), source.getHeight(), false);
        copy.copyFrom(source);
        ResourceLocation id = ProlificPainting.id("painted_head/" + skin.getNamespace() + "/" + skin.getPath());
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(copy));
        return new Gray(id, now);
    }

    /** Called every client tick: frees gray copies no painted head used lately. */
    public static void tick() {
        long now = Util.getMillis();
        if (GRAY.isEmpty() || now - lastSweep < SWEEP_EVERY_MS) return;
        lastSweep = now;
        Iterator<Gray> it = GRAY.values().iterator();
        while (it.hasNext()) {
            Gray entry = it.next();
            if (now - entry.lastUsed()[0] > UNUSED_MS) {
                free(entry);
                it.remove();
            }
        }
    }

    /** Resource reload, paint brightness change or disconnect. */
    public static void clear() {
        RenderSystem.recordRenderCall(() -> {
            GRAY.values().forEach(SkullPainting::free);
            GRAY.clear();
        });
    }

    private static void free(Gray entry) {
        if (entry.id() != null) Minecraft.getInstance().getTextureManager().release(entry.id());
    }
}
