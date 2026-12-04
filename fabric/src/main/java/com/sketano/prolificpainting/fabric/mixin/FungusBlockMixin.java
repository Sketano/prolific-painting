package com.sketano.prolificpainting.fabric.mixin;

import com.sketano.prolificpainting.painting.PaintCarry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FungusBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A painted fungus grows into a painted huge fungus. Same reason as TreeGrowerMixin. */
@Mixin(FungusBlock.class)
abstract class FungusBlockMixin {
    @Inject(method = "performBonemeal", at = @At("HEAD"))
    private void prolificpainting$onGrow(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, CallbackInfo ci) {
        PaintCarry.onGrowFeature(level, pos);
    }
}
