package com.sketano.prolificpainting.neoforge.mixin;

import com.sketano.prolificpainting.client.blockentity.BlockEntityPainting;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The one Mixin in the mod. There is no loader event around block-entity rendering, so this
 * swaps the buffers a painted block entity draws into for painting ones (see BlockEntityPainting).
 * Unpainted block entities get their buffers back unchanged. It only modifies an argument (no
 * redirects or overwrites), so other mods hooking the same method still work. Turned off at runtime
 * by the client option paintBlockEntities.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource prolificpainting$paintBlockEntity(MultiBufferSource buffers, BlockEntity blockEntity) {
        return BlockEntityPainting.wrap(blockEntity, buffers);
    }
}
