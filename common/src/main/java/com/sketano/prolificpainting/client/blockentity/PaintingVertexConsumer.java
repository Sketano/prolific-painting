package com.sketano.prolificpainting.client.blockentity;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Passes vertices through to the real buffer, but painted: color multiplied by the paint, texture
 * coordinates moved to the paintable copy of whichever sprite they fall in, and full brightness
 * for glow paint. Only used while drawing a painted block entity. Also handles block models a
 * renderer draws itself (Create's sliding doors while they open).
 */
final class PaintingVertexConsumer implements VertexConsumer {
    private final VertexConsumer delegate;
    private final SpriteIndex pairs;
    private final int r, g, b;
    private final boolean glow;
    /** The last sprite hit; consecutive vertices almost always share it. */
    private BlockEntityPainting.SpritePair last;

    PaintingVertexConsumer(VertexConsumer delegate, SpriteIndex pairs, int rgb, boolean glow) {
        this.delegate = delegate;
        this.pairs = pairs;
        this.r = (rgb >> 16) & 0xFF;
        this.g = (rgb >> 8) & 0xFF;
        this.b = rgb & 0xFF;
        this.glow = glow;
    }

    // --- Vertex-by-vertex path (Create's SuperByteBuffer, other renderers using the setters) ---
    // Same edge problem as below: a corner sits on the border of its sprite and the next one in the
    // atlas, so one vertex can't tell its sprite (picking the neighbour stretched the quad across the
    // atlas: Sketano's brass door). Vertices 0 and 2 of a quad are opposite corners, so their middle
    // is inside the right sprite. The first three vertices are held back until vertex 3 starts, then
    // all go out remapped with that sprite; vertex 3 itself streams straight through.
    private static final int HELD = 3;
    private final float[] hx = new float[HELD], hy = new float[HELD], hz = new float[HELD], hu = new float[HELD], hv = new float[HELD];
    private final float[] hnx = new float[HELD], hny = new float[HELD], hnz = new float[HELD];
    private final int[] hr = new int[HELD], hg = new int[HELD], hb = new int[HELD], ha = new int[HELD];
    private final int[] hu1 = new int[HELD], hv1 = new int[HELD], hu2 = new int[HELD], hv2 = new int[HELD];
    private final int[] hSet = new int[HELD];
    private static final int COLOR = 1, UV = 2, UV1 = 4, UV2 = 8, NORMAL = 16;
    /** Index of the vertex being written in the current quad (0–3). */
    private int vertex = -1;
    /** Sprite for the current quad's last vertex, decided when it starts. */
    private BlockEntityPainting.SpritePair quadPair;

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        vertex = (vertex + 1) % QUAD;
        if (vertex < HELD) {
            hx[vertex] = x; hy[vertex] = y; hz[vertex] = z;
            hSet[vertex] = 0;
            return this;
        }
        // Vertex 3: the quad's sprite is known now; send the held vertices, then this one live.
        quadPair = (hSet[0] & hSet[2] & UV) != 0 ? find((hu[0] + hu[2]) / 2f, (hv[0] + hv[2]) / 2f) : null;
        for (int k = 0; k < HELD; k++) {
            delegate.addVertex(hx[k], hy[k], hz[k]);
            int set = hSet[k];
            if ((set & COLOR) != 0) setPainted(hr[k], hg[k], hb[k], ha[k]);
            if ((set & UV) != 0) delegate.setUv(remapU(quadPair, hu[k]), remapV(quadPair, hv[k]));
            if ((set & UV1) != 0) delegate.setUv1(hu1[k], hv1[k]);
            if (glow) delegate.setLight(LightTexture.FULL_BRIGHT);
            else if ((set & UV2) != 0) delegate.setUv2(hu2[k], hv2[k]);
            if ((set & NORMAL) != 0) delegate.setNormal(hnx[k], hny[k], hnz[k]);
        }
        delegate.addVertex(x, y, z);
        if (glow) delegate.setLight(LightTexture.FULL_BRIGHT);
        return this;
    }

    private boolean holding() {
        return vertex >= 0 && vertex < HELD;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        if (holding()) {
            hr[vertex] = red; hg[vertex] = green; hb[vertex] = blue; ha[vertex] = alpha;
            hSet[vertex] |= COLOR;
        } else {
            setPainted(red, green, blue, alpha);
        }
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        if (holding()) {
            hu[vertex] = u; hv[vertex] = v;
            hSet[vertex] |= UV;
        } else {
            delegate.setUv(remapU(quadPair, u), remapV(quadPair, v));
        }
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        if (holding()) {
            hu1[vertex] = u; hv1[vertex] = v;
            hSet[vertex] |= UV1;
        } else {
            delegate.setUv1(u, v);
        }
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        if (holding()) {
            hu2[vertex] = u; hv2[vertex] = v;
            hSet[vertex] |= UV2;
        } else if (!glow) {
            delegate.setUv2(u, v);
        }
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        if (holding()) {
            hnx[vertex] = x; hny[vertex] = y; hnz[vertex] = z;
            hSet[vertex] |= NORMAL;
        } else {
            delegate.setNormal(x, y, z);
        }
        return this;
    }

    /**
     * Paint color times the renderer's color. Glow paint ignores the renderer's shading (side faces
     * darkened, ambient occlusion), like glowing painted blocks in the world do.
     */
    private void setPainted(int red, int green, int blue, int alpha) {
        if (glow) delegate.setColor(r, g, b, alpha);
        else delegate.setColor(red * r / 255, green * g / 255, blue * b / 255, alpha);
    }

    private static float remapU(BlockEntityPainting.SpritePair pair, float u) {
        if (pair == null) return u;
        TextureAtlasSprite from = pair.original(), to = pair.paintable();
        return to.getU0() + (u - from.getU0()) / (from.getU1() - from.getU0()) * (to.getU1() - to.getU0());
    }

    private static float remapV(BlockEntityPainting.SpritePair pair, float v) {
        if (pair == null) return v;
        TextureAtlasSprite from = pair.original(), to = pair.paintable();
        return to.getV0() + (v - from.getV0()) / (from.getV1() - from.getV0()) * (to.getV1() - to.getV0());
    }

    // --- Bulk path (used by all model parts: chests, beds, signs...) ---
    // A vertex on the edge of a sprite is also on the edge of its neighbour in the atlas, so one
    // vertex alone can't tell which sprite it belongs to. Model parts always send whole quads
    // (4 vertices), so we collect each quad and look up the sprite under its middle instead.
    private static final int QUAD = 4;
    private final float[] qx = new float[QUAD], qy = new float[QUAD], qz = new float[QUAD], qu = new float[QUAD], qv = new float[QUAD];
    private final float[] qnx = new float[QUAD], qny = new float[QUAD], qnz = new float[QUAD];
    private final int[] qColor = new int[QUAD], qOverlay = new int[QUAD], qLight = new int[QUAD];
    private int queued;

    /** Real buffers override this with a fast path that skips the setters, so it must be handled too. */
    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        int i = queued++;
        qx[i] = x; qy[i] = y; qz[i] = z; qColor[i] = color; qu[i] = u; qv[i] = v;
        qOverlay[i] = overlay; qLight[i] = light; qnx[i] = nx; qny[i] = ny; qnz[i] = nz;
        if (queued < QUAD) return;
        queued = 0;

        BlockEntityPainting.SpritePair pair = find((qu[0] + qu[1] + qu[2] + qu[3]) / 4f, (qv[0] + qv[1] + qv[2] + qv[3]) / 4f);
        for (int k = 0; k < QUAD; k++) {
            float uu = qu[k], vv = qv[k];
            if (pair != null) {
                TextureAtlasSprite from = pair.original(), to = pair.paintable();
                uu = to.getU0() + (uu - from.getU0()) / (from.getU1() - from.getU0()) * (to.getU1() - to.getU0());
                vv = to.getV0() + (vv - from.getV0()) / (from.getV1() - from.getV0()) * (to.getV1() - to.getV0());
            }
            int c = qColor[k];
            int painted = glow ? (c & 0xFF000000) | (r << 16) | (g << 8) | b : (c & 0xFF000000)
                    | ((((c >> 16) & 0xFF) * r / 255) << 16)
                    | ((((c >> 8) & 0xFF) * g / 255) << 8)
                    | ((c & 0xFF) * b / 255);
            delegate.addVertex(qx[k], qy[k], qz[k], painted, uu, vv, qOverlay[k], glow ? LightTexture.FULL_BRIGHT : qLight[k], qnx[k], qny[k], qnz[k]);
        }
    }

    private BlockEntityPainting.SpritePair find(float u, float v) {
        if (last != null && SpriteIndex.contains(last.original(), u, v)) return last;
        BlockEntityPainting.SpritePair pair = pairs.find(u, v);
        if (pair != null) last = pair;
        return pair;
    }
}
