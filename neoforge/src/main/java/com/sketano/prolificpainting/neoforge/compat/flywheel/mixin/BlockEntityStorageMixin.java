package com.sketano.prolificpainting.neoforge.compat.flywheel.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.sketano.prolificpainting.neoforge.compat.flywheel.FlywheelPaint;
import dev.engine_room.flywheel.api.visual.BlockEntityVisual;
import dev.engine_room.flywheel.api.visualization.BlockEntityVisualizer;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Where Flywheel builds a block entity's visual: a painted block entity's visual gets a context that
 * hands out painted models (see FlywheelPaint). No event exists for this. Only changes the context
 * argument of that one call. Optional: only applied with Flywheel installed; if Flywheel renames this
 * internal class, machine parts just stay unpainted.
 *
 * <p>Wraps the {@code createVisual} call itself, not the method's argument (Dec 4, Sketano: painted
 * cogwheels on Sable sub-levels showed unpainted with Flywheel on). Sable wraps the same call and, for
 * block entities on a sub-level, swaps the context for that sub-level's shared embedding, which threw
 * our painted context away. Wrapped operations stack: with a lower priority than Sable's (1000) this
 * one is applied first, so it sits inside Sable's and paints whatever context reaches Flywheel.
 * If the order were ever reversed, sub-level parts would only fall back to unpainted.
 */
@Mixin(targets = "dev.engine_room.flywheel.impl.visualization.storage.BlockEntityStorage", remap = false, priority = 500)
public abstract class BlockEntityStorageMixin {
    @WrapOperation(method = "createRaw(Ldev/engine_room/flywheel/api/visualization/VisualizationContext;Lnet/minecraft/world/level/block/entity/BlockEntity;F)Ldev/engine_room/flywheel/api/visual/BlockEntityVisual;",
            at = @At(value = "INVOKE", target = "Ldev/engine_room/flywheel/api/visualization/BlockEntityVisualizer;createVisual(Ldev/engine_room/flywheel/api/visualization/VisualizationContext;Lnet/minecraft/world/level/block/entity/BlockEntity;F)Ldev/engine_room/flywheel/api/visual/BlockEntityVisual;"))
    private BlockEntityVisual<?> prolificpainting$paint(BlockEntityVisualizer<?> visualizer, VisualizationContext context,
                                                      BlockEntity blockEntity, float partialTick, Operation<BlockEntityVisual<?>> original) {
        return original.call(visualizer, FlywheelPaint.wrap(context, blockEntity), blockEntity, partialTick);
    }
}
