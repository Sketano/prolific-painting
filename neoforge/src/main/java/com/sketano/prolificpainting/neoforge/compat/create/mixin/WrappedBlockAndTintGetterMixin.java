package com.sketano.prolificpainting.neoforge.compat.create.mixin;

import com.sketano.prolificpainting.client.PaintLookup;
import com.simibubi.create.foundation.utility.worldWrappers.WrappedBlockAndTintGetter;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Create builds a moving contraption's mesh (with Flywheel) through this wrapper around the
 * contraption's own render world. Marking it as a wrapper lets the paint lookup reach that world.
 */
@Mixin(WrappedBlockAndTintGetter.class)
public abstract class WrappedBlockAndTintGetterMixin implements PaintLookup.WrappingLevel {
    @Shadow
    @Final
    protected BlockAndTintGetter wrapped;

    @Override
    public BlockAndTintGetter prolificpainting$wrapped() {
        return wrapped;
    }
}
