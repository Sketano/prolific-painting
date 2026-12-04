package com.sketano.prolificpainting.roller.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
 * Draws the paint roller in two parts so the paint cylinder can spin (see {@link RollerSpin}).
 * The parts are Sketano's model split into two files; the item model itself points to
 * "builtin/entity" and keeps the hand/GUI positions. Each loader calls this from its own
 * code-drawn-item hook.
 */
public final class RollerItemRendering {
    public static final ResourceLocation HANDLE = ProlificPainting.id("item/paint_roller_handle");
    public static final ResourceLocation PAINT = ProlificPainting.id("item/paint_roller_paint");
    /** The extra models the loader must load. */
    public static final List<ResourceLocation> MODELS = List.of(HANDLE, PAINT);

    /** Center of the cylinder in the model, in blocks (Blockbench units / 16). It spins around the X axis. */
    private static final float PIVOT_X = 8 / 16f, PIVOT_Y = 23.5f / 16f, PIVOT_Z = 8 / 16f;

    private RollerItemRendering() {}

    public static void render(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        ItemRenderer items = mc.getItemRenderer();
        var buffer = ItemRenderer.getFoilBufferDirect(buffers, Sheets.cutoutBlockSheet(), true, stack.hasFoil());
        items.renderModelLists(ToolModels.lookup.apply(HANDLE), stack, light, overlay, pose, buffer);

        float angle = RollerSpin.angle(stack, mc.getTimer().getGameTimeDeltaPartialTick(false));
        pose.pushPose();
        pose.translate(PIVOT_X, PIVOT_Y, PIVOT_Z);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z);
        items.renderModelLists(ToolModels.lookup.apply(PAINT), stack, light, overlay, pose, buffer);
        pose.popPose();
    }
}
