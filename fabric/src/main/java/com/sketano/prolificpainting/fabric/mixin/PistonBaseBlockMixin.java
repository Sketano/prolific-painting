package com.sketano.prolificpainting.fabric.mixin;

import com.sketano.prolificpainting.painting.PistonPaint;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Pistons keep paint on what they move (PistonPaint needs "a piston is about to move" and "it
 * moved"). Fabric has no piston events, so these mark the same three spots where NeoForge fires
 * PistonEvent.Pre (extend and retract) and PistonEvent.Post.
 */
@Mixin(PistonBaseBlock.class)
abstract class PistonBaseBlockMixin {
    /** Extending: right before vanilla moves the blocks in front. */
    @Inject(method = "triggerEvent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/piston/PistonBaseBlock;moveBlocks(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Z)Z",
            ordinal = 0))
    private void prolificpainting$beforeExtend(BlockState state, Level level, BlockPos pos, int id, int param, CallbackInfoReturnable<Boolean> cir) {
        if (level instanceof ServerLevel server) PistonPaint.onPistonMove(server, pos, state.getValue(BlockStateProperties.FACING), true);
    }

    /** Retracting: before vanilla touches the head (the first block-entity lookup in that branch). */
    @Inject(method = "triggerEvent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;",
            ordinal = 0))
    private void prolificpainting$beforeRetract(BlockState state, Level level, BlockPos pos, int id, int param, CallbackInfoReturnable<Boolean> cir) {
        if (level instanceof ServerLevel server) PistonPaint.onPistonMove(server, pos, state.getValue(BlockStateProperties.FACING), false);
    }

    /** The move happened (vanilla returns true only then). */
    @Inject(method = "triggerEvent", at = @At("RETURN"))
    private void prolificpainting$afterMove(BlockState state, Level level, BlockPos pos, int id, int param, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && level instanceof ServerLevel server) PistonPaint.onPistonMoved(server, pos);
    }
}
