package com.sketano.prolificpainting.sponge.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.HeldToolClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * Client-only first-person motion of the Scrubbing Sponge: while scrubbing, the sponge moves up and
 * down like it's being rubbed over a surface, easing in when you start and settling when you stop.
 *
 * Only your own first-person hand (other players see the normal held item). Updated once per client
 * tick; rendering interpolates between ticks, so it's smooth at any frame rate and costs nothing
 * while not scrubbing. Client option animateScrubbingSponge.
 */
public final class ScrubBob {
    /** Ticks for one full up-and-down stroke. */
    private static final float STROKE_TICKS = 8f;
    /** How far the sponge moves up and down, in blocks (from the middle). */
    private static final float AMPLITUDE = 0.07f;
    /** How quickly the motion fades in and out each tick (0-1). */
    private static final float EASE = 0.35f;
    private static final float STOPPED = 0.01f;

    private static float phase, previousPhase, strength, previousStrength;

    private ScrubBob() {}

    /** Called every client tick. */
    public static void tick() {
        previousPhase = phase;
        previousStrength = strength;
        LocalPlayer player = Minecraft.getInstance().player;
        boolean scrubbing = player != null && PaintSettings.animateScrubbingSponge && HeldToolClient.isHolding(player)
                && (player.getMainHandItem().is(ModContent.scrubbingSponge.get()) || player.getOffhandItem().is(ModContent.scrubbingSponge.get()));
        strength += ((scrubbing ? 1f : 0f) - strength) * EASE;
        if (!scrubbing && strength < STOPPED) {
            strength = previousStrength = 0f;
            phase = previousPhase = 0f; // next stroke starts from the middle
            return;
        }
        phase += Mth.TWO_PI / STROKE_TICKS;
        if (phase > Mth.TWO_PI) { // keep it small; same shift on both keeps interpolation smooth
            phase -= Mth.TWO_PI;
            previousPhase -= Mth.TWO_PI;
        }
    }

    /** Vertical offset in blocks for the first-person sponge right now (0 when not scrubbing). */
    public static float offset(float partialTick) {
        if (strength == 0f && previousStrength == 0f) return 0f;
        float p = Mth.lerp(partialTick, previousPhase, phase);
        float s = Mth.lerp(partialTick, previousStrength, strength);
        return Mth.sin(p) * AMPLITUDE * s;
    }
}
