package com.sketano.prolificpainting.neoforge.compat.create;

import com.sketano.prolificpainting.painting.PaintEntry;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;

/** Added to Create's contraptions and their render worlds by our Create mixins. */
public interface ContraptionPaintHolder {
    /** Paint of the contraption's blocks, by their position inside the contraption. */
    Map<BlockPos, PaintEntry> prolificpainting$paint();

    /** For a contraption's render world: where its paint comes from. */
    interface RenderLevel {
        void prolificpainting$setPaint(Function<BlockPos, PaintEntry> paint);
    }
}
