package com.sketano.prolificpainting.client;

import net.minecraft.client.renderer.block.model.BakedQuad;

/**
 * The light a block face carries in its own vertex data ("baked" light), as glow paint uses: our
 * glowing quads bake full brightness (see {@link PaintedQuads}). Vanilla with NeoForge keeps the
 * brighter of baked and world light when drawing, but some render paths drop the baked part
 * (Dec 4, Sketano: glow paint on Create contraptions didn't glow); the contraption Mixins use this to
 * put it back. Allocation-free; safe from any thread.
 */
public final class BakedLight {
    private BakedLight() {}

    /** Ints per vertex in block quads (position 3, color, uv 2, light, normal). */
    private static final int STRIDE = 8;
    /** Where the packed light sits in a vertex. */
    private static final int LIGHT = 6;

    /** The baked packed light of one vertex (0–3), or 0 if the quad has no such data. */
    public static int of(BakedQuad quad, int vertex) {
        int[] data = quad.getVertices();
        int i = vertex * STRIDE + LIGHT;
        return i < data.length ? data[i] : 0;
    }

    /** The brighter of two packed lights, block and sky light separately (same rule NeoForge uses). */
    public static int max(int a, int b) {
        int block = Math.max(a & 0xFFFF, b & 0xFFFF);
        int sky = Math.max((a >>> 16) & 0xFFFF, (b >>> 16) & 0xFFFF);
        return block | (sky << 16);
    }

    /** In place: each vertex's light raised to its baked light. Quads without baked light are left as they are. */
    public static void merge(BakedQuad quad, int[] lightmap) {
        for (int k = 0; k < lightmap.length && k < 4; k++) {
            int baked = of(quad, k);
            if (baked != 0) lightmap[k] = max(lightmap[k], baked);
        }
    }
}
