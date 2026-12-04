package com.sketano.prolificpainting.neoforge.client;

import com.sketano.prolificpainting.tools.PaintTools;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Picks the brush's model: the painted-tip model while it has paint, otherwise whatever vanilla
 * (or a resource pack) would show, including the brushing animation frames. We wrap vanilla's
 * choice instead of replacing the brush model file, so resource packs that retexture the brush still work.
 */
public final class PaintedBrushOverrides extends ItemOverrides {
    private final ItemOverrides original;
    private final BakedModel paintedModel;

    public PaintedBrushOverrides(ItemOverrides original, BakedModel paintedModel) {
        this.original = original;
        this.paintedModel = paintedModel;
    }

    @Nullable
    @Override
    public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
        if (PaintTools.shownPaint(stack, com.sketano.prolificpainting.client.ClientHooks.otherHand(entity, stack)) != null) return paintedModel;
        return original.resolve(model, stack, level, entity, seed);
    }

}
