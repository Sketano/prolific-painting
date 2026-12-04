package com.sketano.prolificpainting.neoforge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.spray.client.SprayPush;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the spray can in two parts so its nozzle and cap ("push") can press down while spraying
 * ({@link SprayPush}). Sketano's model split into two files; the item model points here
 * ("builtin/entity") and keeps the hand/GUI positions. The "Paint" band is tinted via item colors.
 */
public final class SprayCanItemRenderer extends BlockEntityWithoutLevelRenderer {
    static final ModelResourceLocation BODY = ModelResourceLocation.standalone(ProlificPainting.id("item/spray_can_body"));
    static final ModelResourceLocation PUSH = ModelResourceLocation.standalone(ProlificPainting.id("item/spray_can_push"));

    public SprayCanItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        ItemRenderer items = mc.getItemRenderer();
        var buffer = ItemRenderer.getFoilBufferDirect(buffers, Sheets.cutoutBlockSheet(), true, stack.hasFoil());
        items.renderModelLists(mc.getModelManager().getModel(BODY), stack, light, overlay, pose, buffer);

        float push = SprayPush.push(stack, mc.getTimer().getGameTimeDeltaPartialTick(false));
        pose.pushPose();
        pose.translate(0, -push * SprayPush.MAX_PUSH_PIXELS / 16f, 0);
        items.renderModelLists(mc.getModelManager().getModel(PUSH), stack, light, overlay, pose, buffer);
        pose.popPose();
    }
}
