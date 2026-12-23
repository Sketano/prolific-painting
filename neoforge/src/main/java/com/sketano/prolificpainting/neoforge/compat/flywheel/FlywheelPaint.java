package com.sketano.prolificpainting.neoforge.compat.flywheel;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.PaintLookup;
import com.sketano.prolificpainting.client.blockentity.BlockEntityPainting;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintFamilies;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.instance.InstanceType;
import dev.engine_room.flywheel.api.instance.Instancer;
import dev.engine_room.flywheel.api.instance.InstancerProvider;
import dev.engine_room.flywheel.api.material.CardinalLightingMode;
import dev.engine_room.flywheel.api.material.Material;
import dev.engine_room.flywheel.api.model.IndexSequence;
import dev.engine_room.flywheel.api.model.Mesh;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.vertex.MutableVertexList;
import dev.engine_room.flywheel.api.visualization.VisualEmbedding;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.joml.Vector4fc;

/**
 * Paint on Create's machine parts drawn by Flywheel (Nov 30; Sketano: full Create integration is a
 * main goal). With Flywheel on, a block entity's moving parts (shafts, cogs, belts, fans, press
 * heads...) are instances of shared models, not drawn by its renderer, so the block-entity painting
 * never saw them.
 *
 * <p>Generic, not per machine: when Flywheel builds the visual of a painted block entity (one small
 * Mixin, {@code BlockEntityStorageMixin}), the visual gets a wrapped context. Every model it asks
 * for is swapped for a painted copy: same quads, texture coordinates moved to each sprite's
 * paintable (gray) copy and colors multiplied by the paint, like painted blocks. One copy per model
 * and paint, shared by every block entity with that paint, so instances still batch. Glow paint
 * also turns off the shading and lightmap for those meshes. Repainting or scrubbing rebuilds that
 * block entity's visual. Client only; only loaded with Flywheel installed.
 */
public final class FlywheelPaint {
    private FlywheelPaint() {}

    /** Instances made from painted models. Weak: instances deleted by their visual just drop out. */
    private static final java.util.Set<Instance> PAINTED_INSTANCES = java.util.Collections.newSetFromMap(new WeakHashMap<>());

    public static boolean isPainted(Instance instance) {
        return !PAINTED_INSTANCES.isEmpty() && PAINTED_INSTANCES.contains(instance);
    }

    /**
     * Texture scrolling for painted instances (Create's belts; Nov 30, Sketano saw painted belts flicker
     * to other textures every cycle). The shader adds the distance from the sprite to its scroll
     * sprite; painted meshes use the gray copies, so the distance must be between the gray copies.
     * Returns {du, dv}, or null if either sprite has no gray copy.
     */
    @org.jetbrains.annotations.Nullable
    public static float[] paintedShift(net.minecraft.client.renderer.texture.TextureAtlasSprite original, net.minecraft.client.renderer.texture.TextureAtlasSprite target) {
        var from = com.sketano.prolificpainting.client.texture.PaintableSprites.paintable(original);
        var to = com.sketano.prolificpainting.client.texture.PaintableSprites.paintable(target);
        if (from == original || to == target) return null;
        return new float[] {to.getU0() - from.getU0(), to.getV0() - from.getV0()};
    }

    /** Painted model copies: original model → (color | glow) → copy. Render thread only. */
    private static final Map<Model, Map<Long, Model>> MODELS = new WeakHashMap<>();

    /** From the Mixin: the context a block entity's visual is created with. */
    public static VisualizationContext wrap(VisualizationContext context, BlockEntity blockEntity) {
        if (!PaintSettings.paintBlockEntities || blockEntity.getLevel() == null) return context;
        PaintEntry paint = PaintLookup.get(blockEntity.getLevel(), blockEntity.getBlockPos());
        if (paint == null || !PaintFamilies.keepsPaint(paint.block(), blockEntity.getBlockState())) return context;
        // Parts drawn by special code don't say which face they belong to: with paint on separate
        // faces they stay unpainted, rather than all taking one face's color.
        if (paint.faces() != null) return context;
        return new PaintedContext(context, paint.color() & 0xFFFFFF, paint.glow());
    }

    // --- Rebuilding visuals when paint changes ---

    /** Paint at this spot changed: rebuild the visual of the block entity there, if Flywheel draws one. */
    public static void paintChanged(BlockPos pos) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !VisualizationManager.supportsVisualization(level)) return;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) requeue(level, blockEntity);
    }

    /** A chunk's paint arrived (usually just after its block entities got their visuals): rebuild those. */
    public static void chunkPaintChanged(ChunkPos pos) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !VisualizationManager.supportsVisualization(level)) return;
        LevelChunk chunk = level.getChunkSource().getChunk(pos.x, pos.z, false);
        if (chunk == null) return;
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            if (PaintLookup.get(level, blockEntity.getBlockPos()) != null) requeue(level, blockEntity);
        }
    }

    /** Block entities removed last tick, to be added back (with their new paint) this tick. */
    private static final java.util.Set<BlockEntity> READD = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    /**
     * Rebuilds a visual: removed now, added back on the next client tick. Removing and re-adding in
     * the same frame left Flywheel drawing nothing for another block entity that kept the old model
     * (found in testing: a plain cogwheel next to newly painted ones vanished).
     */
    private static void requeue(ClientLevel level, BlockEntity blockEntity) {
        VisualizationManager manager = VisualizationManager.get(level);
        if (manager == null) return;
        manager.blockEntities().queueRemove(blockEntity);
        READD.add(blockEntity);
    }

    /** Every client tick. */
    public static void tick() {
        if (READD.isEmpty()) return;
        ClientLevel level = Minecraft.getInstance().level;
        VisualizationManager manager = level == null ? null : VisualizationManager.get(level);
        if (manager != null) {
            for (BlockEntity blockEntity : READD) {
                if (!blockEntity.isRemoved() && blockEntity.getLevel() == level) manager.blockEntities().queueAdd(blockEntity);
            }
        }
        READD.clear();
    }

    /** Textures were reloaded: painted copies point at old sprites. */
    public static void clear() {
        MODELS.clear();
        READD.clear();
        PAINTED_INSTANCES.clear();
    }

    static Model painted(Model original, int rgb, boolean glow) {
        long key = (glow ? 1L << 32 : 0L) | rgb;
        return MODELS.computeIfAbsent(original, m -> new HashMap<>()).computeIfAbsent(key, k -> new PaintedModel(original, rgb, glow));
    }

    private record PaintedContext(VisualizationContext delegate, int rgb, boolean glow) implements VisualizationContext {
        @Override
        public InstancerProvider instancerProvider() {
            InstancerProvider provider = delegate.instancerProvider();
            return new InstancerProvider() {
                @Override
                public <I extends Instance> Instancer<I> instancer(InstanceType<I> type, Model model, int bias) {
                    Instancer<I> instancer = provider.instancer(type, painted(model, rgb, glow), bias);
                    // Remember the instances, so scrolling textures (belts) can aim at the gray copies too.
                    return new Instancer<>() {
                        @Override
                        public I createInstance() {
                            I instance = instancer.createInstance();
                            PAINTED_INSTANCES.add(instance);
                            return instance;
                        }

                        @Override
                        public void stealInstance(I instance) {
                            instancer.stealInstance(instance);
                            PAINTED_INSTANCES.add(instance);
                        }
                    };
                }
            };
        }

        @Override
        public Vec3i renderOrigin() {
            return delegate.renderOrigin();
        }

        @Override
        public VisualEmbedding createEmbedding(Vec3i renderOrigin) {
            return delegate.createEmbedding(renderOrigin);
        }
    }

    private static final class PaintedModel implements Model {
        private final Model original;
        private final List<ConfiguredMesh> meshes;

        PaintedModel(Model original, int rgb, boolean glow) {
            this.original = original;
            List<ConfiguredMesh> list = new ArrayList<>();
            for (ConfiguredMesh mesh : original.meshes()) {
                list.add(new ConfiguredMesh(glow ? new GlowMaterial(mesh.material()) : mesh.material(), new PaintedMesh(mesh.mesh(), rgb, glow)));
            }
            this.meshes = List.copyOf(list);
        }

        @Override
        public List<ConfiguredMesh> meshes() {
            return meshes;
        }

        @Override
        public Vector4fc boundingSphere() {
            return original.boundingSphere();
        }
    }

    /** A mesh written out painted: sprites moved to their gray copies, colors times the paint. */
    private record PaintedMesh(Mesh delegate, int rgb, boolean glow) implements Mesh {
        @Override
        public int vertexCount() {
            return delegate.vertexCount();
        }

        @Override
        public void write(MutableVertexList vertices) {
            delegate.write(vertices);
            float pr = ((rgb >> 16) & 0xFF) / 255f, pg = ((rgb >> 8) & 0xFF) / 255f, pb = (rgb & 0xFF) / 255f;
            // Only this mesh's own vertices: the list can be a window on a buffer shared with other meshes.
            int count = Math.min(delegate.vertexCount(), vertices.vertexCount());
            // Meshes from block models are quads; a corner sits on a sprite's border, so the sprite
            // is found from the middle of each quad (vertices 0 and 2), not per vertex.
            boolean quads = count % 4 == 0;
            for (int quad = 0; quad < count; quad += 4) {
                BlockEntityPainting.SpritePair pair = quads
                        ? BlockEntityPainting.blockSprite((vertices.u(quad) + vertices.u(quad + 2)) / 2f, (vertices.v(quad) + vertices.v(quad + 2)) / 2f)
                        : null;
                for (int i = quad; i < Math.min(quad + 4, count); i++) {
                    if (pair != null) {
                        var from = pair.original();
                        var to = pair.paintable();
                        vertices.u(i, to.getU0() + (vertices.u(i) - from.getU0()) / (from.getU1() - from.getU0()) * (to.getU1() - to.getU0()));
                        vertices.v(i, to.getV0() + (vertices.v(i) - from.getV0()) / (from.getV1() - from.getV0()) * (to.getV1() - to.getV0()));
                    }
                    if (glow) {
                        vertices.r(i, pr);
                        vertices.g(i, pg);
                        vertices.b(i, pb);
                    } else {
                        vertices.r(i, vertices.r(i) * pr);
                        vertices.g(i, vertices.g(i) * pg);
                        vertices.b(i, vertices.b(i) * pb);
                    }
                }
            }
        }

        @Override
        public IndexSequence indexSequence() {
            return delegate.indexSequence();
        }

        @Override
        public int indexCount() {
            return delegate.indexCount();
        }

        @Override
        public Vector4fc boundingSphere() {
            return delegate.boundingSphere();
        }
    }

    /** Glow paint: no lightmap and no side shading, like glowing painted blocks. */
    private record GlowMaterial(Material delegate) implements Material {
        @Override public dev.engine_room.flywheel.api.material.MaterialShaders shaders() { return delegate.shaders(); }
        @Override public dev.engine_room.flywheel.api.material.FogShader fog() { return delegate.fog(); }
        @Override public dev.engine_room.flywheel.api.material.CutoutShader cutout() { return delegate.cutout(); }
        @Override public dev.engine_room.flywheel.api.material.LightShader light() { return delegate.light(); }
        @Override public net.minecraft.resources.ResourceLocation texture() { return delegate.texture(); }
        @Override public boolean blur() { return delegate.blur(); }
        @Override public boolean mipmap() { return delegate.mipmap(); }
        @Override public boolean backfaceCulling() { return delegate.backfaceCulling(); }
        @Override public boolean polygonOffset() { return delegate.polygonOffset(); }
        @Override public dev.engine_room.flywheel.api.material.DepthTest depthTest() { return delegate.depthTest(); }
        @Override public dev.engine_room.flywheel.api.material.Transparency transparency() { return delegate.transparency(); }
        @Override public dev.engine_room.flywheel.api.material.WriteMask writeMask() { return delegate.writeMask(); }
        @Override public boolean useOverlay() { return delegate.useOverlay(); }
        @Override public boolean useLight() { return false; }
        @Override public CardinalLightingMode cardinalLightingMode() { return CardinalLightingMode.OFF; }
        @Override public boolean ambientOcclusion() { return false; }
    }
}
