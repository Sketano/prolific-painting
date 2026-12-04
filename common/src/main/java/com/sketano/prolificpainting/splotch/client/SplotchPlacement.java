package com.sketano.prolificpainting.splotch.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sketano.prolificpainting.splotch.HitSpot;
import com.sketano.prolificpainting.splotch.Splotch;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Finds where on a mob's skin a splotch goes, from where the paint hit its body ({@link HitSpot}).
 *
 * <p>The first time a splotch is drawn, the mob's model (already posed for this frame) is drawn
 * once into a {@link Recorder} instead of the screen. That gives every face's position, facing and
 * skin area. The paint's flight path is traced into the model and the first face it crosses wins,
 * like a real projectile; the skin pixel where it crosses becomes the blob's center. If the path
 * misses the model (a grazing shot on the hitbox), the face closest to the hit point that faces the
 * shooter is used instead. Faces whose skin pixel is see-through
 * (a player's jacket and sleeve layers, mostly) are skipped, so paint lands on what you can see.
 *
 * <p>The result is remembered per splotch, so this runs once per hit, not every frame. Works with
 * any model built from vanilla-style cubes; anything else falls back to the random spots.
 * Render thread only.
 */
public final class SplotchPlacement {
    /** How far back along the paint's path (blocks) the trace starts, so it begins outside the model. */
    private static final double RAY_BACK = 3.0;
    /** If the closest face is farther than this, the model isn't where we think (a GUI preview): try later. */
    private static final double MAX_FACE_DISTANCE = 1.0;

    /**
     * Where a splotch goes on the skin: blob center in pixels plus the skin areas it may cover.
     * x &lt; 0 means it couldn't be placed (it uses the random spot), remembered so we don't retry.
     */
    record Placement(HitSpot hit, ResourceLocation skin, int x, int y, int[] areas) {
        static Placement failed(HitSpot hit, ResourceLocation skin) {
            return new Placement(hit, skin, -1, -1, new int[0]);
        }

        boolean ok() {
            return x >= 0;
        }
    }

    /** By entity id, then splotch variant (unique per entity). */
    private static final Int2ObjectOpenHashMap<Int2ObjectMap<Placement>> PLACEMENTS = new Int2ObjectOpenHashMap<>();
    private static final Recorder RECORDER = new Recorder();

    private SplotchPlacement() {}

    /**
     * The blob shape (skin pixels) for a splotch placed where it hit, or null to use the random spot
     * instead (no hit point, the model can't be read, or the skin can't be read).
     */
    @Nullable
    public static int[] shape(LivingEntity entity, Splotch splotch, ResourceLocation skin, EntityModel<?> model,
                                           PoseStack pose, int light, int overlay, float partialTick) {
        HitSpot hit = splotch.hit();
        if (hit == null) return null;
        Int2ObjectMap<Placement> byVariant = PLACEMENTS.computeIfAbsent(entity.getId(), id -> new Int2ObjectOpenHashMap<>());
        Placement placement = byVariant.get(splotch.variant());
        if (placement == null || !placement.hit().equals(hit) || !placement.skin().equals(skin)) {
            placement = place(entity, hit, skin, model, pose, light, overlay, partialTick);
            if (placement == null) return null; // not now (e.g. drawn in a GUI); try again next frame
            byVariant.put(splotch.variant(), placement);
        }
        if (!placement.ok()) return null;
        return SplotchTextures.placedShape(skin, placement.x(), placement.y(), splotch.variant(), placement.areas());
    }

    /**
     * True if the splotch hasn't been placed yet because its model couldn't be read this frame (drawn
     * in a GUI): it's left out for now rather than drawn at a random spot.
     */
    public static boolean pending(LivingEntity entity, Splotch splotch) {
        Int2ObjectMap<Placement> byVariant = PLACEMENTS.get(entity.getId());
        Placement placement = byVariant == null ? null : byVariant.get(splotch.variant());
        return placement == null || !placement.hit().equals(splotch.hit());
    }

    /** The entity is gone or lost its splotches. */
    public static void forget(int entityId) {
        PLACEMENTS.remove(entityId);
    }

    public static void clear() {
        PLACEMENTS.clear();
    }

    @Nullable
    private static Placement place(LivingEntity entity, HitSpot hit, ResourceLocation skin, EntityModel<?> model,
                                   PoseStack pose, int light, int overlay, float partialTick) {
        int[] size = SplotchTextures.size(skin);
        if (size == null) return Placement.failed(hit, skin);
        RECORDER.reset();
        model.renderToBuffer(pose, RECORDER, light, overlay, -1);
        if (RECORDER.faces() == 0) return Placement.failed(hit, skin);

        // The hit point in the same space the faces were recorded in (world, relative to the camera).
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 point = entity.getPosition(partialTick).add(hit.offset(bodyYaw, entity.getBbWidth(), entity.getBbHeight())).subtract(camera);

        Vec3 dir = hit.direction(bodyYaw);
        boolean hasDir = dir.lengthSqr() > 1e-6;
        int best = -1;
        double[] uv = new double[2], bestUv = new double[2];

        // 1. Follow the paint's path: the first face it crosses, entering from the outside.
        if (hasDir) {
            dir = dir.normalize();
            double ox = point.x - dir.x * RAY_BACK, oy = point.y - dir.y * RAY_BACK, oz = point.z - dir.z * RAY_BACK;
            double nearest = Double.MAX_VALUE;
            for (int f = 0; f < RECORDER.faces(); f++) {
                if (!RECORDER.facesAgainst(f, dir.x, dir.y, dir.z)) continue;
                double t = RECORDER.rayHit(f, ox, oy, oz, dir.x, dir.y, dir.z, uv);
                if (t < 0 || t >= nearest || !opaqueAt(skin, size, uv)) continue;
                nearest = t;
                best = f;
                bestUv[0] = uv[0];
                bestUv[1] = uv[1];
            }
        }
        // 2. Missed the model: the closest face to the hit point that faces the shooter (or the point).
        if (best < 0) {
            double bestDistance = Double.MAX_VALUE;
            for (int f = 0; f < RECORDER.faces(); f++) {
                boolean facing = hasDir ? RECORDER.facesAgainst(f, dir.x, dir.y, dir.z) : RECORDER.facing(f, point.x, point.y, point.z);
                if (!facing) continue;
                double distance = RECORDER.distance(f, point.x, point.y, point.z, uv);
                if (distance >= bestDistance || !opaqueAt(skin, size, uv)) continue;
                best = f;
                bestDistance = distance;
                bestUv[0] = uv[0];
                bestUv[1] = uv[1];
            }
            if (best < 0) return Placement.failed(hit, skin);
            if (bestDistance > MAX_FACE_DISTANCE) return null;
        }

        // Skin areas the blob may cover: the hit face and the faces sharing an edge with it (the rest
        // of that body part's box), so paint wraps round an edge but never jumps to another body part
        // that happens to sit next to it on the skin.
        IntArrayList areas = new IntArrayList();
        for (int f = 0; f < RECORDER.faces(); f++) {
            if (f == best || RECORDER.sharesEdge(f, best)) RECORDER.addArea(f, size, areas);
        }
        int x = Mth.clamp((int) (bestUv[0] * size[0]), 0, size[0] - 1);
        int y = Mth.clamp((int) (bestUv[1] * size[1]), 0, size[1] - 1);
        return new Placement(hit, skin, x, y, areas.toIntArray());
    }

    private static boolean opaqueAt(ResourceLocation skin, int[] size, double[] uv) {
        int px = Mth.clamp((int) (uv[0] * size[0]), 0, size[0] - 1);
        int py = Mth.clamp((int) (uv[1] * size[1]), 0, size[1] - 1);
        return SplotchTextures.opaque(skin, px, py); // false: see-through skin there (outer layer)
    }

    /**
     * Collects the faces (quads) of a model as it's drawn: corner positions, facing and skin
     * coordinates. Reused; holds plain arrays so recording allocates nothing per face.
     */
    static final class Recorder implements VertexConsumer {
        private static final int MAX_FACES = 2048;
        private final float[] pos = new float[MAX_FACES * 4 * 3];
        private final float[] tex = new float[MAX_FACES * 4 * 2];
        private final float[] normal = new float[MAX_FACES * 3];
        private int vertices;

        void reset() {
            vertices = 0;
        }

        int faces() {
            return Math.min(vertices, MAX_FACES * 4) / 4;
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            addVertex(x, y, z).setUv(u, v).setNormal(nx, ny, nz);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (vertices < MAX_FACES * 4) {
                pos[vertices * 3] = x;
                pos[vertices * 3 + 1] = y;
                pos[vertices * 3 + 2] = z;
            }
            vertices++;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            int i = vertices - 1;
            if (i >= 0 && i < MAX_FACES * 4) {
                tex[i * 2] = u;
                tex[i * 2 + 1] = v;
            }
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            int i = vertices - 1;
            if (i >= 0 && i < MAX_FACES * 4 && i % 4 == 0) {
                normal[i / 4 * 3] = x;
                normal[i / 4 * 3 + 1] = y;
                normal[i / 4 * 3 + 2] = z;
            }
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }

        /** True if the two faces have two corners in the same place (neighbors on one box). */
        boolean sharesEdge(int f, int g) {
            int shared = 0;
            for (int i = 0; i < 4; i++) {
                int a = f * 12 + i * 3;
                for (int j = 0; j < 4; j++) {
                    int b = g * 12 + j * 3;
                    if (Math.abs(pos[a] - pos[b]) < 1e-4f && Math.abs(pos[a + 1] - pos[b + 1]) < 1e-4f
                            && Math.abs(pos[a + 2] - pos[b + 2]) < 1e-4f) {
                        if (++shared >= 2) return true;
                        break;
                    }
                }
            }
            return false;
        }

        /** True if the face's outside points against this direction (something flying that way can hit it). */
        boolean facesAgainst(int f, double dx, double dy, double dz) {
            return dx * normal[f * 3] + dy * normal[f * 3 + 1] + dz * normal[f * 3 + 2] < 0;
        }

        /**
         * Where a ray from (ox, oy, oz) along (dx, dy, dz) crosses the face: the distance along the
         * ray, or -1 if it misses. Writes the skin coordinates of the crossing to {@code uvOut}.
         */
        double rayHit(int f, double ox, double oy, double oz, double dx, double dy, double dz, double[] uvOut) {
            int c = f * 12;
            double px = pos[c], py = pos[c + 1], pz = pos[c + 2];
            double ax = pos[c + 3] - px, ay = pos[c + 4] - py, az = pos[c + 5] - pz;
            double bx = pos[c + 9] - px, by = pos[c + 10] - py, bz = pos[c + 11] - pz;
            // Plane normal from the edges (the recorded one can be zero for flat parts).
            double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            double denom = nx * dx + ny * dy + nz * dz;
            if (Math.abs(denom) < 1e-12) return -1;
            double t = (nx * (px - ox) + ny * (py - oy) + nz * (pz - oz)) / denom;
            if (t < 0) return -1;
            double hx = ox + dx * t - px, hy = oy + dy * t - py, hz = oz + dz * t - pz;
            double aa = ax * ax + ay * ay + az * az, bb = bx * bx + by * by + bz * bz;
            if (aa < 1e-12 || bb < 1e-12) return -1;
            double s = (hx * ax + hy * ay + hz * az) / aa, r = (hx * bx + hy * by + hz * bz) / bb;
            if (s < 0 || s > 1 || r < 0 || r > 1) return -1;
            int u = f * 8;
            uvOut[0] = tex[u] + (tex[u + 2] - tex[u]) * s + (tex[u + 6] - tex[u]) * r;
            uvOut[1] = tex[u + 1] + (tex[u + 3] - tex[u + 1]) * s + (tex[u + 7] - tex[u + 1]) * r;
            return t;
        }

        /** True if the point is on the outer side of the face. */
        boolean facing(int f, double x, double y, double z) {
            int c = f * 12;
            double dx = x - pos[c], dy = y - pos[c + 1], dz = z - pos[c + 2];
            return dx * normal[f * 3] + dy * normal[f * 3 + 1] + dz * normal[f * 3 + 2] >= -1e-3;
        }

        /**
         * Distance from the point to the face (a parallelogram from corner 0 along edges 0→1 and
         * 0→3), and the skin coordinates of the closest point on it, written to {@code uvOut}.
         */
        double distance(int f, double x, double y, double z, double[] uvOut) {
            int c = f * 12;
            double ox = pos[c], oy = pos[c + 1], oz = pos[c + 2];
            double ax = pos[c + 3] - ox, ay = pos[c + 4] - oy, az = pos[c + 5] - oz;
            double bx = pos[c + 9] - ox, by = pos[c + 10] - oy, bz = pos[c + 11] - oz;
            double px = x - ox, py = y - oy, pz = z - oz;
            double aa = ax * ax + ay * ay + az * az, bb = bx * bx + by * by + bz * bz;
            double s = aa > 1e-9 ? Mth.clamp((px * ax + py * ay + pz * az) / aa, 0, 1) : 0;
            double t = bb > 1e-9 ? Mth.clamp((px * bx + py * by + pz * bz) / bb, 0, 1) : 0;
            double qx = ox + ax * s + bx * t, qy = oy + ay * s + by * t, qz = oz + az * s + bz * t;
            int u = f * 8;
            uvOut[0] = tex[u] + (tex[u + 2] - tex[u]) * s + (tex[u + 6] - tex[u]) * t;
            uvOut[1] = tex[u + 1] + (tex[u + 3] - tex[u + 1]) * s + (tex[u + 7] - tex[u + 1]) * t;
            double dx = x - qx, dy = y - qy, dz = z - qz;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        /** Adds the face's skin area as pixel bounds (x0, y0, x1, y1, inclusive). */
        void addArea(int f, int[] size, IntArrayList out) {
            int u = f * 8;
            float u0 = Float.MAX_VALUE, v0 = Float.MAX_VALUE, u1 = -Float.MAX_VALUE, v1 = -Float.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                u0 = Math.min(u0, tex[u + i * 2]);
                u1 = Math.max(u1, tex[u + i * 2]);
                v0 = Math.min(v0, tex[u + i * 2 + 1]);
                v1 = Math.max(v1, tex[u + i * 2 + 1]);
            }
            out.add(Mth.clamp(Mth.floor(u0 * size[0] + 1e-4), 0, size[0] - 1));
            out.add(Mth.clamp(Mth.floor(v0 * size[1] + 1e-4), 0, size[1] - 1));
            out.add(Mth.clamp(Mth.ceil(u1 * size[0] - 1e-4) - 1, 0, size[0] - 1));
            out.add(Mth.clamp(Mth.ceil(v1 * size[1] - 1e-4) - 1, 0, size[1] - 1));
        }
    }
}
