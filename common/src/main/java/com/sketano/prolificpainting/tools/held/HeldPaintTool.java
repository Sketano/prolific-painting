package com.sketano.prolificpainting.tools.held;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * An item that keeps working while the use button is held down (roller, spray can, paint gun).
 *
 * These don't use vanilla's "using an item" state (like drawing a bow), because that slows the
 * player down. Instead the client tells the server when the button goes down and up (one tiny
 * packet each), and the server runs {@link #heldAct} on a timer in between. See {@link HeldTools}.
 */
public interface HeldPaintTool {
    /** Ticks between actions while held (1 = every tick). The first action happens immediately. */
    int heldInterval(ServerPlayer player, ItemStack stack);

    /** Do one action (paint, fire...). Server only. @return false to stop (e.g. out of paint). */
    boolean heldAct(ServerPlayer player, InteractionHand hand, ItemStack stack);

    /** Whether holding the button right now would do anything (client and server). */
    boolean canHold(net.minecraft.world.entity.player.Player player, InteractionHand hand, ItemStack stack);

    /**
     * True for tools paced by their own item cooldown (the paint gun): holding the button through a
     * cooldown keeps the tool "held" and it acts again as soon as the cooldown ends. False (default):
     * a press during a cooldown (just dipped) is ignored, so holding the click after dipping doesn't
     * paint the cauldron's surroundings.
     */
    default boolean waitsOutCooldown() {
        return false;
    }

    /**
     * True (default) for tools that are dipped into or washed in cauldrons and paint buckets: clicking
     * one of those stays a normal click, so it dips instead of painting. False for tools that never
     * dip (the Scrubbing Sponge), which keep working on them, so a painted cauldron can be scrubbed.
     */
    default boolean dipsInContainers() {
        return true;
    }
}
