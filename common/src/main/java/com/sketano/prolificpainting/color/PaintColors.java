package com.sketano.prolificpainting.color;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.DyeColor;

/**
 * The fixed list of paint colors, built once at startup from vanilla's dye list. Dye mods that add
 * to that list (Dye Depot does) are included automatically. Block states and (later) paint fluids
 * are created from this list, so it must be the same on server and client: it is, as long as both
 * have the same mods, which Minecraft already requires.
 *
 * Also answers "which dye is this paint closest to" for paint that is stored as a plain color
 * (painted blocks, Distant Horizons). Thread-safe: Distant Horizons asks from its own threads.
 */
public final class PaintColors {
    private static final DyeColor[] DYES = DyeColor.values();
    /** Answers of {@link #closestDye}, kept because tooltips and LOD building ask for the same few colors over and over. */
    private static final Map<Integer, DyeColor> CLOSEST = new ConcurrentHashMap<>();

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

    /** The dye whose color is closest to this RGB. Paint normally comes from a dye, so it's usually exact. */
    public static DyeColor closestDye(int rgb) {
        return CLOSEST.computeIfAbsent(rgb & 0xFFFFFF, PaintColors::search);
    }

    private static DyeColor search(int rgb) {
        DyeColor best = DyeColor.WHITE;
        long bestDistance = Long.MAX_VALUE;
        for (DyeColor dye : DYES) { // includes dyes other mods add (Dye Depot)
            int c = dye.getTextureDiffuseColor();
            long dr = ((c >> 16) & 0xFF) - ((rgb >> 16) & 0xFF), dg = ((c >> 8) & 0xFF) - ((rgb >> 8) & 0xFF), db = (c & 0xFF) - (rgb & 0xFF);
            long distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = dye;
            }
        }
        return best;
    }
}
