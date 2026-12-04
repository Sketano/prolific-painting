package com.sketano.prolificpainting.neoforge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.roller.client.RollerSpin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the paint roller in two parts so the paint cylinder can spin (see {@link RollerSpin}).
 * The parts are Sketano's model split into two files; the item model itself points here
 * ("builtin/entity") and keeps the hand/GUI positions.
 */
public final class RollerItemRenderer extends BlockEntityWithoutLevelRenderer {
    static final ModelResourceLocation HANDLE = ModelResourceLocation.standalone(ProlificPainting.id("item/paint_roller_handle"));
    static final ModelResourceLocation PAINT = ModelResourceLocation.standalone(ProlificPainting.id("item/paint_roller_paint"));
    /** Center of the cylinder in the model, in blocks (Blockbench units / 16). It spins around the X axis. */
    private static final float PIVOT_X = 8 / 16f, PIVOT_Y = 23.5f / 16f, PIVOT_Z = 8 / 16f;

    public RollerItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        ItemRenderer items = mc.getItemRenderer();
        var buffer = ItemRenderer.getFoilBufferDirect(buffers, Sheets.cutoutBlockSheet(), true, stack.hasFoil());

        BakedModel handle = mc.getModelManager().getModel(HANDLE);
        items.renderModelLists(handle, stack, light, overlay, pose, buffer);

        float angle = RollerSpin.angle(stack, mc.getTimer().getGameTimeDeltaPartialTick(false));
        pose.pushPose();
        pose.translate(PIVOT_X, PIVOT_Y, PIVOT_Z);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z);
        items.renderModelLists(mc.getModelManager().getModel(PAINT), stack, light, overlay, pose, buffer);
        pose.popPose();
    }
}
