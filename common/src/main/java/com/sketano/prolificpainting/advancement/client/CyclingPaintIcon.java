package com.sketano.prolificpainting.advancement.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.painted.PaintedBlock;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Advancement icons that cycle through paint colors (First Coat's oak planks). An icon opts in with
 * custom data {@code {"prolificpainting:cycle_paint": 1b}} on a block item, so pack makers can use it
 * in their own advancements too. Drawn as a painted block item in each vanilla dye color, one second
 * each, in the creative inventory's rainbow order.
 *
 * Client only; called from small Mixins on the advancement screen and toast. Without them (or for
 * other icons) the icon is drawn unchanged, so its own "painted" color still shows.
 */
public final class CyclingPaintIcon {
    public static final String MARKER = "prolificpainting:cycle_paint";
    private static final long MILLIS_PER_COLOR = 1000;
    /** Vanilla's 16 dyes in creative-inventory order (a rainbow). Mod dyes aren't cycled. */
    private static final DyeColor[] ORDER = {
            DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.BLACK, DyeColor.BROWN, DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW,
            DyeColor.LIME, DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIGHT_BLUE, DyeColor.BLUE, DyeColor.PURPLE, DyeColor.MAGENTA, DyeColor.PINK};

    /** One painted copy per color for each marked icon, made once (no allocations while drawing). */
    private static final Map<ItemStack, ItemStack[]> COPIES = new WeakHashMap<>();

    private CyclingPaintIcon() {}

    /** The stack to draw in place of {@code icon} right now. */
    public static ItemStack current(ItemStack icon) {
        if (!icon.has(DataComponents.CUSTOM_DATA)) return icon; // the usual case: nothing to do
        ItemStack[] copies = COPIES.get(icon);
        if (copies == null) {
            CustomData data = icon.get(DataComponents.CUSTOM_DATA);
            if (data == null || !data.contains(MARKER)) return icon;
            copies = new ItemStack[ORDER.length];
            for (int i = 0; i < ORDER.length; i++) {
                ItemStack copy = icon.copy();
                copy.set(ModContent.paintedBlock.get(), new PaintedBlock(ORDER[i].getTextureDiffuseColor(), false));
                copies[i] = copy;
            }
            COPIES.put(icon, copies);
        }
        // Wall-clock time, so it keeps cycling on screens that pause the game.
        return copies[(int) ((Util.getMillis() / MILLIS_PER_COLOR) % copies.length)];
    }
}
