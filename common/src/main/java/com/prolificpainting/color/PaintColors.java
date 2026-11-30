package com.prolificpainting.color;

import net.minecraft.world.item.DyeColor;

/**
 * The fixed list of paint colors, built once at startup from vanilla's dye list. Dye mods that add
 * to that list (Dye Depot does) are included automatically. Block states and (later) paint fluids
 * are created from this list, so it must be the same on server and client: it is, as long as both
 * have the same mods, which Minecraft already requires.
 */
public final class PaintColors {
    private static final DyeColor[] DYES = DyeColor.values();

    private PaintColors() {}

    public static int count() {
        return DYES.length;
    }

    public static DyeColor dye(int index) {
        return DYES[index];
    }

    /** 0xRRGGBB */
    public static int rgb(int index) {
        return DYES[index].getTextureDiffuseColor() & 0xFFFFFF;
    }

    public static int indexOf(DyeColor dye) {
        for (int i = 0; i < DYES.length; i++) {
            if (DYES[i] == dye) return i;
        }
        return 0;
    }
}
