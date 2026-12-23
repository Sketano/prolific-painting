package com.sketano.prolificpainting.neoforge.compat.sable.mixin;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Paint moves with blocks when Sable turns them into a sub-level. Sable moves blocks with no hook
 * for extra data, so: note the paint before the move, paint the same blocks at their new spots after.
 * The old spots are cleared by the general block-change hook (LevelChunkMixin).
 */
@Mixin(SubLevelAssemblyHelper.class)
public abstract class SubLevelAssemblyHelperMixin {
    @Unique
    private record Moved(BlockPos target, PaintEntry paint) {} // paint already turned with the block

    /** Paint noted before the move. Server thread; moves don't nest. */
    @Unique
    private static List<Moved> prolificpainting$moving;

    @Inject(method = "moveBlocks", at = @At("HEAD"))
    private static void prolificpainting$before(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform, Iterable<BlockPos> blocks, CallbackInfo ci) {
        prolificpainting$moving = null;
        if (!PaintSettings.sablePaint) return;
        List<Moved> moving = new ArrayList<>();
        for (BlockPos pos : blocks) {
            PaintEntry paint = PaintManager.get(level, pos);
            if (paint != null) moving.add(new Moved(transform.apply(pos), paint.turned(transform.getRotation()::rotate)));
        }
        if (!moving.isEmpty()) prolificpainting$moving = moving;
    }

    @Inject(method = "moveBlocks", at = @At("TAIL"))
    private static void prolificpainting$after(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform, Iterable<BlockPos> blocks, CallbackInfo ci) {
        List<Moved> moving = prolificpainting$moving;
        prolificpainting$moving = null;
        if (moving == null) return;
        ServerLevel target = transform.getLevel();
        for (Moved m : moving) {
            if (target.getBlockState(m.target()).getBlock() == m.paint().block()) {
                PaintManager.place(target, m.target(), m.paint());
            }
        }
    }
}
