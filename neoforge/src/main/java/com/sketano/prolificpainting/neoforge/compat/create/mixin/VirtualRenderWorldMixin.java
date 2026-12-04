package com.sketano.prolificpainting.neoforge.compat.create.mixin;

import com.sketano.prolificpainting.client.PaintLookup;
import com.sketano.prolificpainting.neoforge.compat.create.ContraptionPaintHolder;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Create's render worlds use local coordinates. Marking them as their own render world keeps the
 * real world's paint off them; a contraption's world gets the contraption's paint (see
 * {@link ClientContraptionMixin}), any other one shows none.
 */
@Mixin(VirtualRenderWorld.class)
public abstract class VirtualRenderWorldMixin implements PaintLookup.PaintedRenderLevel, ContraptionPaintHolder.RenderLevel {
    @Unique
    @Nullable
    private volatile Function<BlockPos, PaintEntry> prolificpainting$paint;

    @Nullable
    @Override
    public Function<BlockPos, PaintEntry> prolificpainting$paint() {
        return prolificpainting$paint;
    }

    @Override
    public void prolificpainting$setPaint(Function<BlockPos, PaintEntry> paint) {
        this.prolificpainting$paint = paint;
    }
}
