package com.sketano.prolificpainting.spray.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.client.ToolModels;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the spray can in two parts so its nozzle and cap ("push") can press down while spraying
 * ({@link SprayPush}). Sketano's model split into two files; the item model points to
 * "builtin/entity" and keeps the hand/GUI positions. The "Paint" band is tinted via item colors.
 * Each loader calls this from its own code-drawn-item hook.
 */
public final class SprayCanItemRendering {
    public static final ResourceLocation BODY = ProlificPainting.id("item/spray_can_body");
    public static final ResourceLocation PUSH = ProlificPainting.id("item/spray_can_push");
    /** The extra models the loader must load. */
    public static final List<ResourceLocation> MODELS = List.of(BODY, PUSH);

    private SprayCanItemRendering() {}

    public static void render(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        ItemRenderer items = mc.getItemRenderer();
        var buffer = ItemRenderer.getFoilBufferDirect(buffers, Sheets.cutoutBlockSheet(), true, stack.hasFoil());
        items.renderModelLists(ToolModels.lookup.apply(BODY), stack, light, overlay, pose, buffer);

        float push = SprayPush.push(stack, mc.getTimer().getGameTimeDeltaPartialTick(false));
        pose.pushPose();
        pose.translate(0, -push * SprayPush.MAX_PUSH_PIXELS / 16f, 0);
        items.renderModelLists(ToolModels.lookup.apply(PUSH), stack, light, overlay, pose, buffer);
        pose.popPose();
    }
}
