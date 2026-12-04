package com.sketano.prolificpainting.roller.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.HandAnimationStates;
import com.sketano.prolificpainting.client.HeldToolClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only animation of the roller's paint cylinder. While a player is rolling, the cylinder
 * spins at a speed that follows how fast they move (never slower than a minimum), and it eases up to
 * speed when you start and winds down when you stop instead of snapping.
 *
 * Updated once per client tick for players in view; rendering interpolates between ticks so it's
 * smooth at any frame rate. Kept per player and hand, so it doesn't restart when the item updates
 * as paint is used.
 */
public final class RollerSpin {
    /** Minimum spin while rolling, in degrees per tick (standing still still looks like rolling). */
    private static final float MIN_SPEED = 18f;
    /** Extra degrees per tick for each block per tick the player moves. */
    private static final float SPEED_PER_BLOCK = 220f;
    /** Cap so sprint-jumping doesn't turn it into a blur. */
    private static final float MAX_SPEED = 60f;
    /** How quickly speed follows its target each tick (0-1): the start/stop easing. */
    private static final float EASE = 0.25f;
    private static final float STOPPED = 0.05f;

    private static final HandAnimationStates<State> STATES = new HandAnimationStates<>(State::new);

    private static final class State {
        float angle, previousAngle, speed, previousSpeed;
    }

    private RollerSpin() {}

    /** Called every client tick. */
    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            STATES.clear();
            return;
        }
        STATES.prune(level);
        for (Player player : level.players()) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.is(ModContent.paintRoller.get())) update(player, hand, stack);
                else STATES.remove(player, hand);
            }
        }
    }

    private static void update(Player player, InteractionHand hand, ItemStack stack) {
        boolean rolling = HeldToolClient.isHolding(player);
        State state = STATES.get(player, hand, stack, rolling);
        if (state == null) return; // nothing to animate yet
        float target = 0;
        if (rolling && PaintSettings.animateRoller) {
            Vec3 motion = player.position().subtract(player.xo, player.yo, player.zo);
            target = Math.min(MAX_SPEED, MIN_SPEED + (float) motion.length() * SPEED_PER_BLOCK);
        }
        state.previousSpeed = state.speed;
        state.speed += (target - state.speed) * EASE;
        if (!rolling && state.speed < STOPPED) state.speed = 0;
        state.previousAngle = state.angle;
        state.angle = (state.angle + state.speed) % 360f;
        if (state.previousAngle > state.angle) state.previousAngle -= 360f; // keep interpolation going forward
    }

    /** Current angle in degrees for this stack, smoothed between ticks. 0 if it isn't spinning. */
    public static float angle(ItemStack stack, float partialTick) {
        State state = STATES.forRender(stack);
        if (state == null) return 0f;
        return state.previousAngle + (state.angle - state.previousAngle) * partialTick;
    }

    /**
     * How hard the roller is working right now, smoothed between ticks: 0 at rest, 1 at the
     * slowest rolling speed (standing still), up to {@link #MAX_SPEED}/{@link #MIN_SPEED} at full
     * speed. Eases in and out with the spin, so the first-person push follows it (HandMotion).
     */
    public static float effort(ItemStack stack, float partialTick) {
        State state = STATES.forRender(stack);
        if (state == null) return 0f;
        return (state.previousSpeed + (state.speed - state.previousSpeed) * partialTick) / MIN_SPEED;
    }
}
