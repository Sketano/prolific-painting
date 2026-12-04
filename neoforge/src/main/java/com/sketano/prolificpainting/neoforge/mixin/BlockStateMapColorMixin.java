package com.sketano.prolificpainting.neoforge.mixin;

import com.sketano.prolificpainting.painting.PaintMapColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Painted blocks show their paint on maps (see PaintMapColors). Only changes the returned value at
 * the end, after the block (and other mods) had their say, so it stacks with other hooks here.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateMapColorMixin {
    @Inject(method = "getMapColor", at = @At("RETURN"), cancellable = true)
    private void prolificpainting$paintedMapColor(BlockGetter level, BlockPos pos, CallbackInfoReturnable<MapColor> cir) {
        MapColor painted = PaintMapColors.apply((BlockState) (Object) this, level, pos, cir.getReturnValue());
        if (painted != cir.getReturnValue()) cir.setReturnValue(painted);
    }
}
