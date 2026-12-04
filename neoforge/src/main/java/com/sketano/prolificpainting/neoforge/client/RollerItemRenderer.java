package com.sketano.prolificpainting.neoforge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.roller.client.RollerItemRendering;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** NeoForge's hook for the code-drawn roller; the drawing is shared ({@link RollerItemRendering}). */
public final class RollerItemRenderer extends BlockEntityWithoutLevelRenderer {
    public RollerItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        RollerItemRendering.render(stack, pose, buffers, light, overlay);
    }
}
