package com.sketano.prolificpainting.neoforge.client;

import com.sketano.prolificpainting.client.ToolPoses;

import net.minecraft.client.model.HumanoidModel;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * Third-person arm poses while a tool is working. Added to vanilla's arm pose list through
 * NeoForge's enum extension (META-INF/enumextensions.json); client only. The pose math is
 * shared (client/ToolPoses).
 */
public final class ToolArmPoses {
    /** Paint roller: both arms reach out toward where the player is looking (two-handed). */
    public static final EnumProxy<HumanoidModel.ArmPose> ROLLER = new EnumProxy<>(
            HumanoidModel.ArmPose.class, true, (IArmPoseTransformer) (model, entity, arm) -> ToolPoses.roller(model));
    /** Spray can: the spraying arm points where the player is looking. */
    public static final EnumProxy<HumanoidModel.ArmPose> SPRAY = new EnumProxy<>(
            HumanoidModel.ArmPose.class, false, (IArmPoseTransformer) (model, entity, arm) -> ToolPoses.aim(model, arm));
    /** Paint gun: the firing arm aims where the player is looking, like the spray can (own entry so it can change separately). */
    public static final EnumProxy<HumanoidModel.ArmPose> PAINT_GUN = new EnumProxy<>(
            HumanoidModel.ArmPose.class, false, (IArmPoseTransformer) (model, entity, arm) -> ToolPoses.aim(model, arm));

    private ToolArmPoses() {}
}
