package com.sketano.prolificpainting.client.blockentity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Finds which sprite pair a texture coordinate falls in. The block atlas has thousands of sprites,
 * so a list scan per quad would be slow: the atlas is split into a grid, and each cell lists the
 * few sprites overlapping it. Built once per atlas reload; read-only afterwards.
 */
final class SpriteIndex {
    /** 128 × 128 cells: 16–32 px per cell on usual atlas sizes, so a cell holds a handful of sprites. */
    private static final int GRID = 128;
    private static final BlockEntityPainting.SpritePair[] NONE = new BlockEntityPainting.SpritePair[0];

    private final BlockEntityPainting.SpritePair[][] cells = new BlockEntityPainting.SpritePair[GRID * GRID][];
    private final boolean empty;

    SpriteIndex(List<BlockEntityPainting.SpritePair> pairs) {
        @SuppressWarnings("unchecked")
        List<BlockEntityPainting.SpritePair>[] building = new List[GRID * GRID];
        for (BlockEntityPainting.SpritePair pair : pairs) {
            TextureAtlasSprite s = pair.original();
            int u0 = cell(s.getU0()), u1 = cell(s.getU1()), v0 = cell(s.getV0()), v1 = cell(s.getV1());
            for (int v = v0; v <= v1; v++) {
                for (int u = u0; u <= u1; u++) {
                    int i = v * GRID + u;
                    if (building[i] == null) building[i] = new ArrayList<>(2);
                    building[i].add(pair);
                }
            }
        }
        for (int i = 0; i < cells.length; i++) {
            cells[i] = building[i] == null ? NONE : building[i].toArray(NONE);
        }
        empty = pairs.isEmpty();
    }

    boolean isEmpty() {
        return empty;
    }

    @Nullable
    BlockEntityPainting.SpritePair find(float u, float v) {
        for (BlockEntityPainting.SpritePair pair : cells[cell(v) * GRID + cell(u)]) {
            if (contains(pair.original(), u, v)) return pair;
        }
        return null;
    }

    static boolean contains(TextureAtlasSprite s, float u, float v) {
        return u >= s.getU0() && u <= s.getU1() && v >= s.getV0() && v <= s.getV1();
    }

    private static int cell(float coordinate) {
        return Mth.clamp((int) (coordinate * GRID), 0, GRID - 1);
    }
}
