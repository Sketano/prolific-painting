package com.sketano.prolificpainting.tools;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.bucket.BucketContents;
import com.sketano.prolificpainting.palette.PaletteContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * Rules shared by every paint tool (brush, roller, spray can): which items count, how much a dip
 * holds, and where the paint comes from. Paint sources, in order:
 * 1. A palette in the other hand always wins (its selected slot), so you can switch colors without
 *    washing the tool. The tool's own paint is kept for when the palette is put away.
 * 2. A paint bucket in the other hand (Sketano, Nov 30): like a palette, but one paint and much
 *    more of it. The tool paints straight from the bucket; its own paint is kept for later.
 * 3. The tool's own paint.
 */
public final class PaintTools {
    private PaintTools() {}

    /** Items that carry a {@link PaintLoad} and paint with it. */
    public static boolean isTool(ItemStack stack) {
        return stack.is(Items.BRUSH)
                || (stack.is(ModContent.detailBrush.get()) && PaintSettings.detailBrushEnabled)
                || (stack.is(ModContent.paintRoller.get()) && PaintSettings.rollerEnabled)
                || (stack.is(ModContent.sprayCan.get()) && PaintSettings.sprayCanEnabled)
                || (stack.is(ModContent.paintGun.get()) && PaintSettings.paintGunEnabled);
    }

    /** The regular (vanilla) brush or the Detail Brush: they move and drip the same way in your hand. */
    public static boolean isBrush(ItemStack stack) {
        return stack.is(Items.BRUSH) || stack.is(ModContent.detailBrush.get());
    }

    public static boolean isPalette(ItemStack stack) {
        return stack.is(ModContent.palette.get()) && PaintSettings.paletteEnabled;
    }

    /** How much one dip in a paint cauldron gives this item. */
    public static int capacity(ItemStack stack) {
        if (stack.is(ModContent.detailBrush.get())) return PaintSettings.detailBrushStrokesPerDip;
        if (stack.is(ModContent.paintRoller.get())) return PaintSettings.rollerStrokesPerDip;
        if (stack.is(ModContent.sprayCan.get())) return PaintSettings.sprayShotsPerFill;
        if (stack.is(ModContent.paintGun.get())) return PaintSettings.paintGunShotsPerFill;
        if (stack.is(ModContent.palette.get())) return PaintSettings.paletteStrokesPerSlot;
        return PaintSettings.strokesPerDip;
    }

    /** Where a tool in {@code hand} gets its paint from right now, or null if it has none. Never changes anything. */
    @Nullable
    public static Source source(Player player, InteractionHand hand) {
        ItemStack tool = player.getItemInHand(hand);
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        PaintLoad fromPalette = paletteSelection(other);
        if (fromPalette != null) return new Source(player, other, fromPalette, Kind.PALETTE);

        PaintLoad fromBucket = bucketPaint(other);
        if (fromBucket != null) return new Source(player, other, fromBucket, Kind.BUCKET);

        PaintLoad own = tool.get(ModContent.paint.get());
        return own != null ? new Source(player, tool, own, Kind.TOOL) : null;
    }

    /** A bucket's paint as a tool source ({@code amount} = strokes left), or null if this isn't a usable, filled bucket. */
    @Nullable
    public static PaintLoad bucketPaint(ItemStack stack) {
        if (!isBucket(stack)) return null;
        PaintLoad paint = BucketContents.paint(stack);
        return paint == null ? null : paint.withAmount(BucketContents.strokes(stack));
    }

    public static boolean isBucket(ItemStack stack) {
        return stack.is(ModContent.paintBucket.get()) && PaintSettings.paintBucketEnabled;
    }

    /** The selected paint of a palette, or null if this isn't a usable palette or the slot is empty. */
    @Nullable
    public static PaintLoad paletteSelection(ItemStack stack) {
        if (!isPalette(stack)) return null;
        return stack.getOrDefault(ModContent.paletteContents.get(), PaletteContents.EMPTY).selectedPaint();
    }

    public enum Kind { TOOL, PALETTE, BUCKET }

    /** A paint supply: a tool's own load, a palette slot or a paint bucket. */
    public record Source(Player player, ItemStack holder, PaintLoad paint, Kind kind) {
        /** Uses up paint. Free in creative, like other vanilla consumables. */
        public void use(int amount) {
            if (amount <= 0 || player.getAbilities().instabuild) return;
            int left = paint.amount() - amount;
            if (kind == Kind.BUCKET) {
                BucketContents.draw(holder, amount);
            } else if (kind == Kind.PALETTE) {
                PaletteContents palette = holder.getOrDefault(ModContent.paletteContents.get(), PaletteContents.EMPTY);
                holder.set(ModContent.paletteContents.get(), palette.withSlot(palette.selected(), left > 0 ? paint.withAmount(left) : null));
            } else if (left > 0) {
                holder.set(ModContent.paint.get(), paint.withAmount(left));
            } else {
                holder.remove(ModContent.paint.get());
            }
        }

        public int available() {
            return player.getAbilities().instabuild ? Integer.MAX_VALUE : paint.amount();
        }
    }

    /**
     * The paint a tool shows: a palette or bucket held in the other hand wins (see {@link #source}), else its own.
     * {@code otherHand} may be empty when unknown (e.g. items not held by anyone).
     */
    @Nullable
    public static PaintLoad shownPaint(ItemStack stack, ItemStack otherHand) {
        if (stack.is(ModContent.palette.get())) return paletteSelection(stack);
        if (isTool(stack)) {
            PaintLoad fromPalette = paletteSelection(otherHand);
            if (fromPalette != null) return fromPalette;
            PaintLoad fromBucket = bucketPaint(otherHand);
            if (fromBucket != null) return fromBucket;
        }
        return stack.get(ModContent.paint.get());
    }

    /** Item tint (ARGB). Tools and palettes tint layer / tint index 1 (brush tip, roller wool, overlays); the paint bucket tints its liquid (index 0). */
    public static int tint(ItemStack stack, ItemStack otherHand, int layer) {
        boolean bucket = stack.is(ModContent.paintBucket.get());
        if (layer != (bucket ? 0 : 1)) return -1;
        PaintLoad paint = shownPaint(stack, otherHand);
        if (paint != null) return 0xFF000000 | paint.color();
        // A clean roller or empty spray can shows neutral gray, so it doesn't look loaded with white paint.
        return stack.is(ModContent.paintRoller.get()) || stack.is(ModContent.sprayCan.get()) ? CLEAN_GRAY : -1;
    }

    private static final int CLEAN_GRAY = 0xFF9A9A9A;

    /** Re-equip animation only for a different slot or a different item, not for changed paint. */
    public static boolean reequips(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    /**
     * Sneak + right-click in the air with a palette in the other hand switches the palette's slot,
     * so a tool in this hand stays out of the way then. Anywhere else sneaking still paints.
     */
    public static boolean switchesPalette(Player player, InteractionHand hand) {
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return player.isShiftKeyDown() && isPalette(player.getItemInHand(other));
    }
}
