package com.sketano.prolificpainting.fabric.mixin;

import com.sketano.prolificpainting.painting.PaintCarry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A painted mushroom grows into a painted huge mushroom. Same reason as TreeGrowerMixin. */
@Mixin(MushroomBlock.class)
abstract class MushroomBlockMixin {
    @Inject(method = "growMushroom", at = @At("HEAD"))
    private void prolificpainting$onGrow(ServerLevel level, BlockPos pos, BlockState state, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
        PaintCarry.onGrowFeature(level, pos);
    }
}
