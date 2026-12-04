package com.sketano.prolificpainting.fabric.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.client.ClientHooks;
import com.sketano.prolificpainting.client.PaintedQuads;
import com.sketano.prolificpainting.painted.PaintedBlock;
import com.sketano.prolificpainting.tools.PaintTools;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Item models on Fabric, matching NeoForge's: the brush shows its painted tip while it has paint,
 * and painted block items look painted in hand and in the inventory. Both work by wrapping the
 * item model's overrides (vanilla's "which model for this stack" step), so the model files and
 * resource packs that retexture them are left alone.
 */
final class PaintedItemModels {
    private PaintedItemModels() {}

    /** The painted-tip brush model, loaded as an extra model (see FabricModels). */
    static final ResourceLocation PAINTED_BRUSH = com.sketano.prolificpainting.ProlificPainting.id("item/painted_brush");

    /** The vanilla brush model, whose overrides pick the painted tip while the brush has paint. */
    static BakedModel brush(BakedModel original) {
        ItemOverrides overrides = new ItemOverrides() {
            @Nullable
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                if (PaintTools.shownPaint(stack, ClientHooks.otherHand(entity, stack)) != null) {
                    // Looked up when drawn: extra models are only ready once baking has finished.
                    return Minecraft.getInstance().getModelManager().getModel(PAINTED_BRUSH);
                }
                return original.getOverrides().resolve(model, stack, level, entity, seed);
            }
        };
        return new WithOverrides(original, overrides);
    }

    /**
     * A block item's model, whose overrides swap in a painted copy for painted stacks. Callers skip
     * models drawn by code (chests, beds): they have no faces to paint, and their renderers often
     * look the model up again and expect their own type.
     */
    static BakedModel blockItem(BakedModel original) {
        return new WithOverrides(original, new PaintedBlockOverrides(original.getOverrides()));
    }

    /** The original model with different overrides. Everything else is passed through. */
    private static final class WithOverrides extends ForwardingBakedModel {
        private final ItemOverrides overrides;

        WithOverrides(BakedModel original, ItemOverrides overrides) {
            this.wrapped = original;
            this.overrides = overrides;
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }

    private static final class PaintedBlockOverrides extends ItemOverrides {
        /** Painted copies per (model, paint). Small and bounded: render thread only. */
        private static final int CACHE_SIZE = 64;
        private final ItemOverrides original;
        private final Map<Key, BakedModel> painted = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Key, BakedModel> eldest) {
                return size() > CACHE_SIZE;
            }
        };

        private record Key(BakedModel model, PaintedBlock paint) {}

        PaintedBlockOverrides(ItemOverrides original) {
            this.original = original;
        }

        @Nullable
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
            BakedModel base = original.resolve(model, stack, level, entity, seed);
            PaintedBlock paint = stack.get(ModContent.paintedBlock.get());
            if (paint == null || base == null) return base;
            return painted.computeIfAbsent(new Key(base, paint), k -> new PaintedCopy(k.model(), k.paint()));
        }
    }

    /**
     * A painted copy of an item model. Faces are converted once per side and kept. A plain vanilla
     * model on purpose (not a forwarding one), so every renderer draws it from these faces.
     * The paint colour is baked into the faces' vertex colours, which vanilla's item renderer ignores
     * (it draws item faces white unless tinted; NeoForge changes that, Fabric doesn't). So when a
     * renderer for Fabric's rendering API is present, the faces are drawn through it, which keeps
     * them (painted block items looked white in the inventory: Sketano, Dec 4).
     */
    private static final class PaintedCopy implements BakedModel {
        private static final Direction[] SIDES = Direction.values();

        private final BakedModel original;
        private final PaintedBlock paint;
        private final Map<Direction, List<BakedQuad>> sides = new EnumMap<>(Direction.class);
        private List<BakedQuad> general;

        PaintedCopy(BakedModel original, PaintedBlock paint) {
            this.original = original;
            this.paint = paint;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            if (side == null) {
                if (general == null) general = paint(original.getQuads(state, null, random));
                return general;
            }
            return sides.computeIfAbsent(side, s -> paint(original.getQuads(state, s, random)));
        }

        @Override
        public boolean useAmbientOcclusion() {
            return original.useAmbientOcclusion();
        }

        @Override
        public boolean isGui3d() {
            return original.isGui3d();
        }

        @Override
        public boolean usesBlockLight() {
            return original.usesBlockLight();
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return original.getParticleIcon();
        }

        @Override
        public ItemTransforms getTransforms() {
            return original.getTransforms();
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY; // already resolved
        }

        @Override
        public boolean isVanillaAdapter() {
            return !RendererAccess.INSTANCE.hasRenderer(); // no renderer: vanilla draws it (white, but no crash)
        }

        @Override
        public void emitItemQuads(ItemStack stack, Supplier<RandomSource> randomSupplier, RenderContext context) {
            RenderMaterial material = material();
            QuadEmitter emitter = context.getEmitter();
            RandomSource random = randomSupplier.get();
            for (int i = 0; i <= SIDES.length; i++) {
                Direction side = i < SIDES.length ? SIDES[i] : null;
                for (BakedQuad quad : getQuads(null, side, random)) {
                    emitter.fromVanilla(quad, material, side);
                    emitter.emit();
                }
            }
        }

        private RenderMaterial material;

        /** Standard faces, or the full-bright glow material for glow paint. Made once per copy. */
        private RenderMaterial material() {
            if (material == null) {
                RenderMaterial standard = RendererAccess.INSTANCE.getRenderer().materialFinder().find();
                material = paint.glow() ? PaintableFabricModel.glowMaterial(standard) : standard;
            }
            return material;
        }

        private List<BakedQuad> paint(List<BakedQuad> quads) {
            List<BakedQuad> out = new ArrayList<>(quads.size());
            for (BakedQuad quad : quads) out.add(PaintedQuads.paint(quad, paint.color(), paint.glow()));
            return out;
        }
    }
}
