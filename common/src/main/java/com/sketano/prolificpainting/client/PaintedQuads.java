package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.client.blockentity.BlockEntityPainting;
import com.sketano.prolificpainting.client.texture.PaintableSprites;
import com.sketano.prolificpainting.painting.PaintEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Turns a block's own model faces into painted ones: same shape, same position, but the texture is
 * swapped for its paintable (grayscale) copy and the paint color is baked into the vertex colors.
 *
 * Because the painted faces *replace* the originals (nothing is drawn on top), there is no
 * flicker, no edge peeking, and smooth lighting / ambient occlusion work exactly like vanilla.
 * Shared by both loaders: NeoForge calls it from a block-model wrapper, Fabric from its
 * rendering API (fabric/client/PaintableFabricModel).
 *
 * Runs on chunk-meshing worker threads. Allocates new quads only for painted blocks.
 */
public final class PaintedQuads {
    /** Vertex layout of block quads (vanilla DefaultVertexFormat.BLOCK): 8 ints per vertex. */
    private static final int STRIDE = 8;
    private static final int COLOR = 3, UV = 4, LIGHT = 6;
    private static final int VERTICES = 4;

    private PaintedQuads() {}

    /**
     * The block's quads with its paint on them. With paint on separate faces, a quad belongs to the
     * face it points at (slanted quads: the nearest one), so "top" covers both steps of a stair.
     */
    public static List<BakedQuad> paint(BlockState state, List<BakedQuad> quads, PaintEntry paint) {
        return paint(quads, paint, state.is(BlockTags.CAULDRONS));
    }

    /** The same for a painted block's item model. The faces are the item's own (see PaintedBlock). */
    public static List<BakedQuad> paintItem(List<BakedQuad> quads, PaintEntry paint) {
        return paint(quads, paint, false);
    }

    private static List<BakedQuad> paint(List<BakedQuad> quads, PaintEntry paint, boolean cauldron) {
        if (quads.isEmpty()) return quads;
        if (!anyPainted(quads, paint)) return quads; // one side at a time is asked for, and it may be bare
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            Direction face = quad.getDirection();
            boolean painted = paint.covers(face) && !(cauldron && isCauldronContents(quad));
            out.add(painted ? paint(quad, paint.color(face), paint.glow(face)) : quad);
        }
        return out;
    }

    private static boolean anyPainted(List<BakedQuad> quads, PaintEntry paint) {
        if (paint.faces() == null) return true;
        for (BakedQuad quad : quads) if (paint.covers(quad.getDirection())) return true;
        return false;
    }

    public static BakedQuad paint(BakedQuad quad, int rgb, boolean glow) {
        int[] v = quad.getVertices().clone();
        TextureAtlasSprite to = paintVertices(v, quad.getSprite(), rgb, glow);
        return quadMaker.make(quad, v, to, -1, glow);
    }

    /**
     * Paints one quad's vertex data (vanilla block layout, 4 vertices) in place: texture moved to
     * the paintable copy, paint multiplied into the vertex colors, full light for glow. Returns the
     * sprite the quad now draws from. {@code named} is the sprite the quad says it uses. Fabric's
     * renderer calls this on its own reusable buffer, so painting costs no extra quad copies there.
     */
    public static TextureAtlasSprite paintVertices(int[] v, TextureAtlasSprite named, int rgb, boolean glow) {
        TextureAtlasSprite from = named;
        TextureAtlasSprite to;
        BlockEntityPainting.SpritePair drawn = spriteOutside(v, from);
        if (drawn != null) {
            from = drawn.original();
            to = drawn.paintable();
        } else {
            to = PaintableSprites.paintable(from);
        }
        float du = from.getU1() - from.getU0(), dv = from.getV1() - from.getV0();
        boolean remap = to != from && du != 0 && dv != 0;
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;

        for (int i = 0; i < VERTICES; i++) {
            int o = i * STRIDE;
            if (remap) {
                float u = Float.intBitsToFloat(v[o + UV]);
                float w = Float.intBitsToFloat(v[o + UV + 1]);
                v[o + UV] = Float.floatToRawIntBits(to.getU0() + (u - from.getU0()) / du * (to.getU1() - to.getU0()));
                v[o + UV + 1] = Float.floatToRawIntBits(to.getV0() + (w - from.getV0()) / dv * (to.getV1() - to.getV0()));
            }
            // Vertex color is stored as ABGR. Multiply, so models that bake their own shading keep it.
            int c = v[o + COLOR];
            int cr = (c & 0xFF) * r / 255, cg = ((c >> 8) & 0xFF) * g / 255, cb = ((c >> 16) & 0xFF) * b / 255;
            v[o + COLOR] = (c & 0xFF000000) | (cb << 16) | (cg << 8) | cr;
            // Glow: bake full brightness. Vanilla and Sodium both use the brighter of baked and world light.
            if (glow) v[o + LIGHT] = LightTexture.FULL_BRIGHT;
        }
        return to;
    }

    /**
     * The sprite a quad really draws from, when it isn't the one the quad names. Connected-texture
     * models (Create's casings and fluid tanks, and mods built the same way) keep the original
     * sprite on the quad but move its texture coordinates into a different sprite (the connected
     * sheet). Remapping relative to the named sprite then pointed into unrelated parts of the
     * atlas, often see-through, so the block turned invisible. The middle of the quad (vertices 0
     * and 2) decides, like for renderer-drawn block models. Null when the quad's own sprite is right
     * (the usual case: one bounds check, no lookup).
     */
    @org.jetbrains.annotations.Nullable
    private static BlockEntityPainting.SpritePair spriteOutside(int[] v, TextureAtlasSprite named) {
        float u = (Float.intBitsToFloat(v[UV]) + Float.intBitsToFloat(v[2 * STRIDE + UV])) * 0.5f;
        float w = (Float.intBitsToFloat(v[UV + 1]) + Float.intBitsToFloat(v[2 * STRIDE + UV + 1])) * 0.5f;
        if (u >= named.getU0() && u <= named.getU1() && w >= named.getV0() && w <= named.getV1()) return null;
        return BlockEntityPainting.blockSprite(u, w);
    }

    /**
     * Glow paint in a cauldron or bucket: its liquid surface (the tinted faces) is drawn at full
     * brightness. The tint (the paint color) is kept; only the light changes.
     */
    public static List<BakedQuad> glowLiquid(List<BakedQuad> quads) {
        List<BakedQuad> out = null;
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad quad = quads.get(i);
            if (!quad.isTinted()) continue;
            if (out == null) out = new ArrayList<>(quads);
            int[] v = quad.getVertices().clone();
            for (int vert = 0; vert < VERTICES; vert++) v[vert * STRIDE + LIGHT] = LightTexture.FULL_BRIGHT;
            out.set(i, quadMaker.make(quad, v, quad.getSprite(), quad.getTintIndex(), true));
        }
        return out == null ? quads : out;
    }

    /**
     * Builds the final quad. Tint index -1: the paint replaces block tints (grass, leaves, water
     * color). Glow paint skips directional shading (and, where the loader supports it, corner
     * shadows) so it reads as evenly lit. Loaders with extra quad features replace this.
     */
    public interface QuadMaker {
        BakedQuad make(BakedQuad original, int[] vertices, TextureAtlasSprite sprite, int tintIndex, boolean glow);
    }

    /** Plain vanilla version; NeoForge swaps in one that also turns off ambient occlusion for glow paint. */
    public static volatile QuadMaker quadMaker = (original, vertices, sprite, tintIndex, glow) ->
            new BakedQuad(vertices, tintIndex, original.getDirection(), sprite, !glow && original.isShade());

    /**
     * The liquid surface inside a cauldron (water, lava, powder snow, paint) keeps its own look;
     * only the cauldron body is painted.
     */
    private static boolean isCauldronContents(BakedQuad quad) {
        return isCauldronContents(quad.isTinted(), quad.getSprite());
    }

    /** The same check from a quad's tint and sprite (Fabric's renderer has no BakedQuad to ask). */
    public static boolean isCauldronContents(boolean tinted, TextureAtlasSprite sprite) {
        if (tinted) return true; // water and paint surfaces are tinted
        String texture = sprite.contents().name().getPath();
        return texture.endsWith("_still") || texture.endsWith("_flow") || texture.equals("block/powder_snow");
    }
}
