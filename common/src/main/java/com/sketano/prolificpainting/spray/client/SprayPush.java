package com.sketano.prolificpainting.spray.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.HandAnimationStates;
import com.sketano.prolificpainting.client.HeldToolClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Client-only animation of the spray can's nozzle and cap ("push" in Sketano's model): pressed down
 * while spraying, back up when released, eased both ways. Same setup as the roller's spin: updated
 * once per client tick, interpolated when drawn, kept per player and hand (survives the item updating as paint is used).
 */
public final class SprayPush {
    /** How far the push group goes down, in model pixels (Sketano: 0.5). */
    public static final float MAX_PUSH_PIXELS = 0.5f;
    /** Share of the remaining distance covered each tick: quick press, slightly softer release. */
    private static final float EASE_DOWN = 0.6f, EASE_UP = 0.4f;
    private static final float REST = 0.01f;

    private static final HandAnimationStates<State> STATES = new HandAnimationStates<>(State::new);

    private static final class State {
        float push, previousPush;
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
        boolean spraying = PaintSettings.animateSprayCan && HeldToolClient.isHolding(player);
        State state = STATES.get(player, hand, stack, spraying);
        if (state == null) return;
        state.previousPush = state.push;
        float target = spraying ? 1f : 0f;
        state.push += (target - state.push) * (spraying ? EASE_DOWN : EASE_UP);
        if (!spraying && state.push < REST) {
            state.push = 0f;
            if (state.previousPush == 0f) STATES.remove(player, hand);
        }
    }

    /** How far down (0 = up, 1 = fully pressed) for this stack, smoothed between ticks. */
    public static float push(ItemStack stack, float partialTick) {
        State state = STATES.forRender(stack);
        return state == null ? 0f : state.previousPush + (state.push - state.previousPush) * partialTick;
    }
}
