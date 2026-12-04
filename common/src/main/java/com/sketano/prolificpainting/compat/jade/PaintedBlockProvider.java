package com.sketano.prolificpainting.compat.jade;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.client.ClientPaintCache;
import com.sketano.prolificpainting.painted.PaintedBlock;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintFamilies;
import com.sketano.prolificpainting.ModContent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Adds the same line painted block items show in their tooltip. Client only. */
enum PaintedBlockProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final ResourceLocation UID = ProlificPainting.id("painted");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        PaintedBlock paint = paint(accessor);
        if (paint != null) tooltip.add(paint.describe());
    }

    /** The block's icon drawn painted (painted block items already render painted). */
    @Override
    public IElement getIcon(BlockAccessor accessor, IPluginConfig config, IElement currentIcon) {
        PaintedBlock paint = paint(accessor);
        if (paint == null) return currentIcon;
        ItemStack stack = new ItemStack(accessor.getBlock());
        if (stack.isEmpty()) return currentIcon;
        stack.set(ModContent.paintedBlock.get(), paint);
        return IElementHelper.get().item(stack);
    }

    @Nullable
    private static PaintedBlock paint(BlockAccessor accessor) {
        PaintEntry paint = ClientPaintCache.get(accessor.getPosition());
        // Same rule as rendering: paint left on a block that has since been replaced doesn't show.
        if (paint == null || !PaintFamilies.keepsPaint(paint.block(), accessor.getBlockState())) return null;
        return new PaintedBlock(paint.color(), paint.glow());
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
