package com.sketano.prolificpainting.fabric.mixin;

import com.sketano.prolificpainting.painting.PaintCarry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A painted sapling grows into a painted tree. Fabric has no "sapling grows" event; NeoForge fires
 * BlockGrowFeatureEvent inside this method. PaintCarry returns at once if the sapling isn't painted.
 */
@Mixin(TreeGrower.class)
abstract class TreeGrowerMixin {
    @Inject(method = "growTree", at = @At("HEAD"))
    private void prolificpainting$onGrow(ServerLevel level, ChunkGenerator generator, BlockPos pos, BlockState state, RandomSource random,
                                        CallbackInfoReturnable<Boolean> cir) {
        PaintCarry.onGrowFeature(level, pos);
    }
}
