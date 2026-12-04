package com.sketano.prolificpainting.tools;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.palette.PaletteContents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Tooltip lines for paint tools. Color names are always written out (never color alone), and
 * glow paint is labelled in words.
 */
public final class PaintTooltips {
    private PaintTooltips() {}

    /** Name of a paint, colored with the paint itself, e.g. "Glowing Red". */
    public static MutableComponent paintName(PaintLoad paint) {
        MutableComponent color = Component.translatableWithFallback("color.minecraft." + paint.dyeName(), paint.dyeName());
        MutableComponent name = paint.glow() ? Component.translatable("tooltip.prolificpainting.glowing", color) : color;
        return name.withStyle(Style.EMPTY.withColor(paint.color()));
    }

    /** For the vanilla brush, added through the loader's tooltip event because we don't own it. */
    public static void appendBrush(ItemStack stack, List<Component> tooltip) {
        if (!stack.is(Items.BRUSH)) return;
        appendLoad(stack, tooltip, "tooltip.prolificpainting.brush.dip");
    }

    /** "Paint: Red", "48 left" or the dip hint when empty. */
    public static void appendLoad(ItemStack stack, List<Component> tooltip, String emptyHintKey) {
        PaintLoad paint = stack.get(ModContent.paint.get());
        if (paint == null) {
            tooltip.add(Component.translatable(emptyHintKey).withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        tooltip.add(Component.translatable("tooltip.prolificpainting.paint", paintName(paint)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.prolificpainting.left", paint.amount()).withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void appendPalette(ItemStack stack, List<Component> tooltip) {
        PaletteContents palette = stack.getOrDefault(ModContent.paletteContents.get(), PaletteContents.EMPTY);
        if (palette.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.prolificpainting.palette.empty").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        for (int i = 0; i < PaletteContents.SLOTS; i++) {
            int slot = i;
            String marker = i == palette.selected() ? "▶ " : "   ";
            palette.slots().get(i).ifPresentOrElse(
                    p -> tooltip.add(Component.literal(marker).append(Component.translatable("tooltip.prolificpainting.palette.slot",
                            slot + 1, paintName(p), p.amount())).withStyle(ChatFormatting.GRAY)),
                    () -> tooltip.add(Component.literal(marker).append(Component.translatable("tooltip.prolificpainting.palette.free", slot + 1))
                            .withStyle(ChatFormatting.DARK_GRAY)));
        }
        tooltip.add(Component.translatable("tooltip.prolificpainting.palette.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

}
