package com.sketano.prolificpainting.fabric.client;

import com.sketano.prolificpainting.bucket.PaintHolderBlock;
import com.sketano.prolificpainting.client.PaintLookup;
import com.sketano.prolificpainting.client.PaintedQuads;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintFamilies;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.model.SpriteFinder;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Fabric's version of NeoForge's PaintableBlockModel: wraps every block model so a painted block
 * swaps its own faces for painted ones while the chunk is built. Nothing is drawn on top, so
 * there's no flicker and smooth lighting just works.
 *
 * How it works: through Fabric's rendering API (supported by Fabric's own renderer and by Sodium),
 * the wrapped model emits its faces as usual; for a painted block a transform repaints each face on
 * the way out, using the same shared code as NeoForge (PaintedQuads). Because the transform sees
 * whatever the wrapped model emits, models from other mods that use this API (connected textures,
 * emissive overlays) are painted too. Unpainted blocks cost one lock-free map lookup and then go
 * straight to the wrapped model.
 *
 * Runs on chunk-meshing threads: only reads shared state.
 */
public final class PaintableFabricModel extends ForwardingBakedModel {
    /** Painted copy of each material for glow paint: full light, no shading or corner shadows. Small and finite. */
    private static final Map<RenderMaterial, RenderMaterial> GLOW_MATERIALS = new ConcurrentHashMap<>();
    /** Reused vertex buffer per meshing thread (one quad, vanilla layout). */
    private static final ThreadLocal<int[]> VERTICES = ThreadLocal.withInitial(() -> new int[QuadView.VANILLA_VERTEX_STRIDE * 4]);

    /** Paint forced onto this model whatever the world says (a falling block, or one a piston moves), or null. */
    @Nullable
    private final PaintEntry fixedPaint;

    public PaintableFabricModel(BakedModel wrapped) {
        this(wrapped, null);
    }

    private PaintableFabricModel(BakedModel wrapped, @Nullable PaintEntry fixedPaint) {
        this.wrapped = wrapped;
        this.fixedPaint = fixedPaint;
    }

    private record Copy(BakedModel model, PaintEntry paint) {}

    /** The last used copies from {@link #withPaint}, so drawing a moving block doesn't build a new model each frame. */
    private static final int MAX_COPIES = 64;
    private static final Map<Copy, BakedModel> COPIES = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Copy, BakedModel> eldest) {
            return size() > MAX_COPIES;
        }
    };

    /** A copy of this model always drawn with {@code paint} (null = always unpainted), wherever it is. Render thread only. */
    public static BakedModel withPaint(BakedModel model, @Nullable PaintEntry paint) {
        BakedModel base = model instanceof PaintableFabricModel paintable ? paintable.wrapped : model;
        return paint == null ? base : COPIES.computeIfAbsent(new Copy(base, paint), copy -> new PaintableFabricModel(copy.model, copy.paint));
    }

    @Override
    public boolean isVanillaAdapter() {
        return false; // we need emitBlockQuads to be called
    }

    @Override
    public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext context) {
        boolean glowLiquid = state.getBlock() instanceof PaintHolderBlock holder && holder.glowingContents(state);
        PaintEntry paint = fixedPaint != null ? fixedPaint : PaintLookup.get(level, pos);
        if (paint != null && !PaintFamilies.keepsPaint(paint.block(), state)) paint = null;
        if (paint == null && !glowLiquid) {
            super.emitBlockQuads(level, state, pos, random, context);
            return;
        }
        context.pushTransform(paint == null ? PaintableFabricModel::glowLiquid
                : new Painter(paint, state.is(BlockTags.CAULDRONS), glowLiquid));
        try {
            super.emitBlockQuads(level, state, pos, random, context);
        } finally {
            context.popTransform();
        }
    }

    /** Repaints each face of one painted block. One per painted block drawn. */
    private record Painter(PaintEntry paint, boolean cauldron, boolean glowLiquid) implements RenderContext.QuadTransform {
        @Override
        public boolean transform(MutableQuadView quad) {
            TextureAtlasSprite sprite = blockSprites().find(quad);
            // The liquid in a cauldron keeps its own look; only the cauldron body is painted.
            if (cauldron && PaintedQuads.isCauldronContents(quad.colorIndex() != -1, sprite)) {
                return !glowLiquid || PaintableFabricModel.glowLiquid(quad);
            }
            Direction face = quad.lightFace(); // the same face BakedQuad.getDirection gives on NeoForge; never null
            if (!paint.covers(face)) return true; // a bare face of a block painted by face
            boolean glow = paint.glow(face);
            int[] v = VERTICES.get();
            quad.toVanilla(v, 0);
            PaintedQuads.paintVertices(v, sprite, paint.color(face), glow);
            quad.fromVanilla(v, 0);
            quad.colorIndex(-1); // the paint replaces block tints (grass, leaves, water color)
            if (glow) quad.material(glowMaterial(quad.material()));
            return true;
        }
    }

    /** Glow paint in a cauldron or bucket: its liquid surface (the tinted faces) at full brightness. */
    private static boolean glowLiquid(MutableQuadView quad) {
        if (quad.colorIndex() == -1) return true;
        quad.lightmap(LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT);
        quad.material(glowMaterial(quad.material()));
        return true;
    }

    static RenderMaterial glowMaterial(RenderMaterial material) {
        return GLOW_MATERIALS.computeIfAbsent(material, m -> RendererAccess.INSTANCE.getRenderer().materialFinder()
                .copyFrom(m).emissive(true).disableDiffuse(true).ambientOcclusion(TriState.FALSE).find());
    }

    private static SpriteFinder blockSprites() {
        return SpriteFinder.get(Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS));
    }
}
