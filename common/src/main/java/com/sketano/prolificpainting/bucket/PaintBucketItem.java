package com.sketano.prolificpainting.bucket;

import com.sketano.prolificpainting.tools.PaintTools;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.tools.PaintLoad;
import com.sketano.prolificpainting.tools.PaintTooltips;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/**
 * Paint bucket item: carries up to 12 cauldron levels of one paint. Fill it from paint cauldrons,
 * place it to dip tools into, or hold it in your other hand to refill a dry tool automatically.
 * (Cauldron filling/pouring is in PaintInteractions; placing is plain BlockItem behavior.)
 */
public class PaintBucketItem extends BlockItem {
    public PaintBucketItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (!PaintSettings.paintBucketEnabled) return InteractionResult.PASS;
        return super.place(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PaintLoad paint = BucketContents.paint(stack);
        if (paint == null) {
            tooltip.add(Component.translatable("tooltip.prolificpainting.bucket.empty").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.prolificpainting.paint", PaintTooltips.paintName(paint)).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.prolificpainting.bucket.levels", paint.amount(), PaintSettings.PAINT_BUCKET_CAPACITY)
                    .withStyle(ChatFormatting.DARK_GRAY));
            int open = BucketContents.open(stack);
            if (open > 0) tooltip.add(Component.translatable("tooltip.prolificpainting.bucket.open", open, PaintSettings.bucketStrokesPerLevel)
                    .withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.translatable("tooltip.prolificpainting.bucket.hint").withStyle(ChatFormatting.DARK_GRAY));
        }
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
