package com.sketano.prolificpainting.neoforge.mixin;

import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every block change goes through here, including ones that skip neighbor updates (Create
 * contraptions, Sable sub-levels, pistons, world editors, /setblock with no updates). Paint follows
 * the keep-paint rule; without this, paint stayed behind at a moved block's old spot and came back
 * when the same kind of block returned there. Cheap: chunks without paint return immediately.
 */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void prolificpainting$blockChanged(BlockPos pos, BlockState state, boolean isMoving, CallbackInfoReturnable<BlockState> cir) {
        if (cir.getReturnValue() == null) return; // nothing changed
        LevelChunk self = (LevelChunk) (Object) this;
        if (self.getLevel() instanceof ServerLevel level) {
            if (Services.PLATFORM.hasPaintData(self)) PaintManager.onBlockChanged(level, pos, state);
            // Falling blocks landing and saplings growing (only while one carrying paint exists).
            if (com.sketano.prolificpainting.painting.PaintCarry.watching()) com.sketano.prolificpainting.painting.PaintCarry.onBlockChanged(level, pos, state);
            // A painted piston's base or head landing (only for a few ticks after one moved).
            if (com.sketano.prolificpainting.painting.PistonPaint.watching()) com.sketano.prolificpainting.painting.PistonPaint.onBlockChanged(level, pos, state);
        }
    }
}
