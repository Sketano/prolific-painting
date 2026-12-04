package com.sketano.prolificpainting.spray.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.HandAnimationStates;
import com.sketano.prolificpainting.client.HeldToolClient;
import com.sketano.prolificpainting.tools.PaintTools;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Client-only animation of the spray can's nozzle and cap ("push" in Sketano's model): pressed down
 * while spraying, back up when released, eased both ways. Same setup as the roller's spin: updated
 * once per client tick, interpolated when drawn, kept per player and hand (survives the item updating as paint is used).
 *
 * Also the can's shakes (Plans §1, Fabric Step 5): a quick rattle when spraying starts after a
 * pause, with a rattle sound everyone nearby hears, and a sputter when the can runs dry. The shakes
 * are drawn in first person only (HandMotion reads {@link #shake}).
 */
public final class SprayPush {
    /** How far the push group goes down, in model pixels (Sketano: 0.5). */
    public static final float MAX_PUSH_PIXELS = 0.5f;
    /** Share of the remaining distance covered each tick: quick press, slightly softer release. */
    private static final float EASE_DOWN = 0.6f, EASE_UP = 0.4f;
    private static final float REST = 0.01f;
    /** Spraying again after at least this many ticks without spraying rattles the can first. */
    private static final int RATTLE_AFTER_IDLE_TICKS = 40;
    /** Rattle: ticks, side-to-side swings, size in blocks. */
    private static final int RATTLE_TICKS = 5;
    private static final float RATTLE_SWINGS = 2f, RATTLE_SIZE = 0.035f;
    /** Sputter when it runs dry: shorter, faster, smaller swings. */
    private static final int SPUTTER_TICKS = 8;
    private static final float SPUTTER_SWINGS = 4f, SPUTTER_SIZE = 0.02f;
    private static final float RATTLE_VOLUME = 0.5f;

    private static final HandAnimationStates<State> STATES = new HandAnimationStates<>(State::new);

    private static final class State {
        float push, previousPush;
        boolean spraying;
        /** Ticks since this hand last sprayed. A new state counts as a long pause. */
        int idleTicks = RATTLE_AFTER_IDLE_TICKS;
        /** Current shake: ticks since it started (-1 = none), its length, swings and size. */
        int shakeAge = -1, shakeTicks;
        float shakeSwings, shakeSize;
    }

    private SprayPush() {}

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
                if (stack.is(ModContent.sprayCan.get())) update(player, hand, stack);
                else STATES.remove(player, hand);
            }
        }
    }

    private static void update(Player player, InteractionHand hand, ItemStack stack) {
        boolean spraying = HeldToolClient.isHolding(player);
        State state = STATES.get(player, hand, stack, spraying);
        if (state == null) return;
        if (spraying && !state.spraying && state.idleTicks >= RATTLE_AFTER_IDLE_TICKS) {
            shake(state, RATTLE_TICKS, RATTLE_SWINGS, RATTLE_SIZE);
            player.level().playLocalSound(player.getX(), player.getEyeY(), player.getZ(), ModContent.sprayRattleSound.get(),
                    SoundSource.PLAYERS, RATTLE_VOLUME, 1f, false);
        } else if (!spraying && state.spraying && ranDry(player, hand, stack)) {
            shake(state, SPUTTER_TICKS, SPUTTER_SWINGS, SPUTTER_SIZE);
        }
        state.spraying = spraying;
        state.idleTicks = spraying ? 0 : Math.min(state.idleTicks + 1, RATTLE_AFTER_IDLE_TICKS);
        if (state.shakeAge >= 0 && ++state.shakeAge >= state.shakeTicks) state.shakeAge = -1;

        boolean pressed = spraying && PaintSettings.animateSprayCan;
        state.previousPush = state.push;
        state.push += ((pressed ? 1f : 0f) - state.push) * (pressed ? EASE_DOWN : EASE_UP);
        if (!pressed && state.push < REST) state.push = 0f;
        // Kept until the pause is long enough to rattle again, so a short break doesn't rattle.
        if (!spraying && state.push == 0f && state.previousPush == 0f && state.shakeAge < 0
                && state.idleTicks >= RATTLE_AFTER_IDLE_TICKS) {
            STATES.remove(player, hand);
        }
    }

    private static boolean ranDry(Player player, InteractionHand hand, ItemStack stack) {
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return PaintTools.shownPaint(stack, player.getItemInHand(other)) == null;
    }

    private static void shake(State state, int ticks, float swings, float size) {
        state.shakeAge = 0;
        state.shakeTicks = ticks;
        state.shakeSwings = swings;
        state.shakeSize = size;
    }

    /** Side-to-side offset in blocks for the can in first person right now (0 when not shaking). */
    public static float shake(ItemStack stack, float partialTick) {
        if (!PaintSettings.animateSprayCan) return 0f;
        State state = STATES.forRender(stack);
        if (state == null || state.shakeAge < 0) return 0f;
        float t = (state.shakeAge + partialTick) / state.shakeTicks;
        if (t >= 1f) return 0f;
        return Mth.sin(t * state.shakeSwings * Mth.TWO_PI) * state.shakeSize * (1f - t); // dies down as it ends
    }

    /** How far down (0 = up, 1 = fully pressed) for this stack, smoothed between ticks. */
    public static float push(ItemStack stack, float partialTick) {
        State state = STATES.forRender(stack);
        return state == null ? 0f : state.previousPush + (state.push - state.previousPush) * partialTick;
    }
}
