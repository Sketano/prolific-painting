package com.sketano.prolificpainting.neoforge.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * Third-person arm poses while a tool is working. Added to vanilla's arm pose list through
 * NeoForge's enum extension (META-INF/enumextensions.json); client only.
 */
public final class ToolArmPoses {
    /** How far each arm turns in toward the middle, so both hands meet on the roller's handle. */
    private static final float ROLLER_INWARD = 0.35f;

    /** Paint roller: both arms reach out toward where the player is looking (two-handed). */
    public static final EnumProxy<HumanoidModel.ArmPose> ROLLER = new EnumProxy<>(
            HumanoidModel.ArmPose.class, true, (IArmPoseTransformer) ToolArmPoses::roller);

    /** Spray can: the spraying arm points where the player is looking. */
    public static final EnumProxy<HumanoidModel.ArmPose> SPRAY = new EnumProxy<>(
            HumanoidModel.ArmPose.class, false, (IArmPoseTransformer) ToolArmPoses::spray);

    /** Paint gun: the firing arm aims where the player is looking, like the spray can (own entry so it can change separately). */
    public static final EnumProxy<HumanoidModel.ArmPose> PAINT_GUN = new EnumProxy<>(
            HumanoidModel.ArmPose.class, false, (IArmPoseTransformer) ToolArmPoses::spray);

    private ToolArmPoses() {}

    private static void roller(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        float pitch = model.head.xRot - Mth.HALF_PI;
        model.rightArm.xRot = pitch;
        model.leftArm.xRot = pitch;
        model.rightArm.yRot = model.head.yRot - ROLLER_INWARD;
        model.leftArm.yRot = model.head.yRot + ROLLER_INWARD;
    }

    private static void spray(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        part.xRot = model.head.xRot - Mth.HALF_PI;
        part.yRot = model.head.yRot;
    }
}
