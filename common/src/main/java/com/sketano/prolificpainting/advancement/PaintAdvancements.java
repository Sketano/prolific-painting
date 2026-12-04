package com.sketano.prolificpainting.advancement;

import com.sketano.prolificpainting.platform.Services;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The mod's advancement triggers. The loader registers them and fills in the suppliers; shared code
 * just calls {@link #painted} and {@link #madeGlowPaint}. Machines that click like a player
 * (Create's deployer) don't earn advancements.
 */
public final class PaintAdvancements {
    public static final String PAINTED_ID = "painted";
    public static final String MADE_GLOW_PAINT_ID = "made_glow_paint";

    /** A player painted a block, mob or player with any paint tool. */
    public static Supplier<PlayerTrigger> paintedTrigger = () -> null;
    /** A player mixed a glow ink sac into paint (cauldron or placed bucket). */
    public static Supplier<PlayerTrigger> madeGlowPaintTrigger = () -> null;

    private PaintAdvancements() {}

    public static void painted(Player player) {
        fire(paintedTrigger, player);
    }

    public static void madeGlowPaint(Player player) {
        fire(madeGlowPaintTrigger, player);
    }

    private static void fire(Supplier<PlayerTrigger> trigger, Player player) {
        if (!(player instanceof ServerPlayer server) || Services.PLATFORM.isFakePlayer(player)) return;
        PlayerTrigger t = trigger.get();
        if (t != null) t.trigger(server);
    }
}
