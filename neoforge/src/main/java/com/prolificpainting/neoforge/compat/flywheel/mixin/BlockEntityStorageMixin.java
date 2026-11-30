package com.prolificpainting.neoforge.compat.flywheel.mixin;

import com.prolificpainting.neoforge.compat.flywheel.FlywheelPaint;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Where Flywheel builds a block entity's visual: a painted block entity's visual gets a context that
 * hands out painted models (see FlywheelPaint). Only changes that one argument. Optional: only
 * applied with Flywheel installed; if Flywheel renames this internal class, machine parts just stay
 * unpainted.
 */
@Mixin(targets = "dev.engine_room.flywheel.impl.visualization.storage.BlockEntityStorage", remap = false)
public abstract class BlockEntityStorageMixin {
    @ModifyVariable(method = "createRaw(Ldev/engine_room/flywheel/api/visualization/VisualizationContext;Lnet/minecraft/world/level/block/entity/BlockEntity;F)Ldev/engine_room/flywheel/api/visual/BlockEntityVisual;",
            at = @At("HEAD"), argsOnly = true)
    private VisualizationContext prolificpainting$paint(VisualizationContext context, VisualizationContext same, BlockEntity blockEntity) {
        return FlywheelPaint.wrap(context, blockEntity);
    }
}
