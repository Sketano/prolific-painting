package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Third-person arm poses while a tool is working, shared by both loaders. NeoForge adds them as new
 * arm poses (neoforge/client/ToolArmPoses); Fabric has no way to add arm poses, so it calls
 * {@link #applyHeld} right after vanilla has posed the arms.
 */
public final class ToolPoses {
    /** How far each arm turns in toward the middle, so both hands meet on the roller's handle. */
    private static final float ROLLER_INWARD = 0.35f;

    private ToolPoses() {}

    /** Paint roller: both arms reach out toward where the player is looking (two-handed). */
    public static void roller(HumanoidModel<?> model) {
        float pitch = model.head.xRot - Mth.HALF_PI;
        model.rightArm.xRot = pitch;
        model.leftArm.xRot = pitch;
        model.rightArm.yRot = model.head.yRot - ROLLER_INWARD;
        model.leftArm.yRot = model.head.yRot + ROLLER_INWARD;
    }

    /** Spray can and paint gun: the working arm points where the player is looking. */
    public static void aim(HumanoidModel<?> model, HumanoidArm arm) {
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        part.xRot = model.head.xRot - Mth.HALF_PI;
        part.yRot = model.head.yRot;
    }

    /** Fabric: poses the arms of an entity that is working a tool (nothing otherwise). */
    public static void applyHeld(HumanoidModel<?> model, LivingEntity entity) {
        if (!HeldToolClient.isHolding(entity)) return;
        for (HumanoidArm arm : HumanoidArm.values()) {
            InteractionHand hand = arm == entity.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            ItemStack stack = entity.getItemInHand(hand);
            if (stack.is(ModContent.paintRoller.get()) && PaintSettings.animateRoller) {
                roller(model);
                return;
            }
            if ((stack.is(ModContent.sprayCan.get()) && PaintSettings.animateSprayCan)
                    || (stack.is(ModContent.paintGun.get()) && PaintSettings.animatePaintGun)) {
                aim(model, arm);
                return;
            }
        }
    }
}
