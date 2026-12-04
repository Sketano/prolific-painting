package com.sketano.prolificpainting.palette;

import com.sketano.prolificpainting.tools.PaintTools;
import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.tools.PaintLoad;
import com.sketano.prolificpainting.tools.PaintTooltips;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Palette: holds up to 6 paints. Dip it into paint cauldrons to fill slots. Hold it in the other hand
 * and a dry brush, roller or spray can paints from its selected slot. Sneak + right-click (in the air)
 * switches to the next filled slot; the new color shows above the hotbar.
 * (Switching method is temporary until a better one is designed.)
 */
public class PaletteItem extends Item {
    public PaletteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!PaintSettings.paletteEnabled || !player.isShiftKeyDown()) return InteractionResultHolder.pass(stack);

        PaletteContents contents = stack.getOrDefault(ModContent.paletteContents.get(), PaletteContents.EMPTY);
        if (!level.isClientSide()) {
            if (contents.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.prolificpainting.palette.empty"), true);
            } else {
                PaletteContents next = contents.selectNext();
                stack.set(ModContent.paletteContents.get(), next);
                PaintLoad paint = next.selectedPaint();
                player.displayClientMessage(Component.translatable("message.prolificpainting.palette.selected",
                        next.selected() + 1, PaintTooltips.paintName(paint), paint.amount()), true);
            }
        }
        level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, 1.5f);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PaintTooltips.appendPalette(stack, tooltip);
    }

    /**
     * Paint amounts change with every stroke; that alone shouldn't replay the "switched item"
     * animation (the tool would keep dipping out of view while in use). Loader hook: NeoForge's
     * IItemExtension method of the same name; Fabric's equivalent goes in its own module.
     */
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return PaintTools.reequips(oldStack, newStack, slotChanged);
    }
}
