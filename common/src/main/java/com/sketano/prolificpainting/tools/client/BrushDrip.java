package com.sketano.prolificpainting.tools.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/**
 * A few drops of paint falling from a freshly dipped brush, just below your hand (Plans §1).
 *
 * Temporary look (Sketano, Dec 4; on the "waiting on Sketano" list): vanilla's falling drip, the
 * one bees drop, tinted to the paint. It has no landing splash, so it can't leave a water-colored
 * splash behind. Only your own brush, client only, nothing sent to the server. Client option
 * animateBrush.
 */
public final class BrushDrip {
    private static final int DROPS = 3;
    /** Ticks before the first drop, then between drops. */
    private static final int FIRST_DELAY = 3, GAP = 7;
    /** Where the drops start, from your eyes: forward, to the side of the brush hand, and down (blocks). */
    private static final double FORWARD = 0.5, SIDE = 0.35, DOWN = 0.45;

    private static int dropsLeft, ticksToNext;
    private static InteractionHand hand = InteractionHand.MAIN_HAND;
    private static float red, green, blue;

    private BrushDrip() {}

    static void start(InteractionHand brushHand, int color) {
        hand = brushHand;
        red = (color >> 16 & 0xFF) / 255f;
        green = (color >> 8 & 0xFF) / 255f;
        blue = (color & 0xFF) / 255f;
        dropsLeft = DROPS;
        ticksToNext = FIRST_DELAY;
    }

    /** Called every client tick. */
    public static void tick() {
        if (dropsLeft == 0) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            dropsLeft = 0;
            return;
        }
        if (--ticksToNext > 0) return;
        dropsLeft--;
        ticksToNext = GAP;
        if (mc.options.particles().get() == ParticleStatus.MINIMAL) return;

        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)); // the player's right, level with the ground
        Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(FORWARD)).add(right.scale(SIDE * side)).subtract(0, DOWN, 0);
        Particle drop = mc.particleEngine.createParticle(ParticleTypes.FALLING_NECTAR, at.x, at.y, at.z, 0, 0, 0);
        if (drop != null) drop.setColor(red, green, blue);
    }
}
