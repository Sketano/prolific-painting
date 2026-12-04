package com.sketano.prolificpainting.tools;

import java.util.function.BiConsumer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Moments the client animates, reported by the shared click code (which runs on both sides) only
 * when it runs on the client. The client sets these at startup (ClientHooks.init); on a dedicated
 * server they stay no-ops, so no client class is ever touched there.
 */
public final class ToolEvents {
    private ToolEvents() {}

    /** The local player dipped this tool or palette into paint of this color (0xRRGGBB). */
    public static volatile DipListener clientDipped = (player, stack, color) -> {};

    /** The local player's dipped brush just painted a block or mob with the brush in this hand. */
    public static volatile BiConsumer<Player, InteractionHand> clientBrushStroke = (player, hand) -> {};

    @FunctionalInterface
    public interface DipListener {
        void dipped(Player player, ItemStack stack, int color);
    }
}
