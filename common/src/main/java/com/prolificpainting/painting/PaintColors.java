package com.prolificpainting.painting;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.DyeColor;

/** Paint color helpers. Thread-safe. */
public final class PaintColors {
    private static final Map<Integer, DyeColor> CLOSEST = new ConcurrentHashMap<>();

    private PaintColors() {}

    /** The dye whose color is closest to this RGB. Paint normally comes from a dye, so it's usually exact. */
    public static DyeColor closestDye(int rgb) {
        return CLOSEST.computeIfAbsent(rgb & 0xFFFFFF, PaintColors::search);
    }

    private static DyeColor search(int rgb) {
        DyeColor best = DyeColor.WHITE;
        long bestDistance = Long.MAX_VALUE;
        for (DyeColor dye : DyeColor.values()) { // includes dyes other mods add (Dye Depot)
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
