package com.sketano.prolificpainting.compat.jade;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.client.ClientPaintCache;
import com.sketano.prolificpainting.painted.PaintedBlock;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintFamilies;
import com.sketano.prolificpainting.ModContent;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Adds "Painted: Lime" for the face the player looks at (nothing if that face is bare), and shows the
 * block's icon painted, face by face. Client only.
 */
enum PaintedBlockProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final ResourceLocation UID = ProlificPainting.id("painted");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        PaintEntry paint = paint(accessor);
        Direction face = accessor.getSide();
        if (paint != null && paint.covers(face)) tooltip.add(PaintedBlock.describe(paint.color(face), paint.glow(face)));
    }

    /** The block's icon drawn painted (painted block items already render painted). */
    @Override
    public IElement getIcon(BlockAccessor accessor, IPluginConfig config, IElement currentIcon) {
        PaintEntry paint = paint(accessor);
        if (paint == null) return currentIcon;
        ItemStack stack = new ItemStack(accessor.getBlock());
        if (stack.isEmpty()) return currentIcon;
        stack.set(ModContent.paintedBlock.get(), PaintedBlock.of(paint, accessor.getBlockState()));
        return IElementHelper.get().item(stack);
    }

    @Nullable
    private static PaintEntry paint(BlockAccessor accessor) {
        PaintEntry paint = ClientPaintCache.get(accessor.getPosition());
        // Same rule as rendering: paint left on a block that has since been replaced doesn't show.
        if (paint == null || !PaintFamilies.keepsPaint(paint.block(), accessor.getBlockState())) return null;
        return paint;
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
