package com.sketano.prolificpainting.tools.held;

import com.sketano.prolificpainting.network.HeldToolStatePayload;
import com.sketano.prolificpainting.platform.Services;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Server side of "hold the button to keep painting". Only players currently holding a tool are in
 * the map, so the per-tick cost is zero when nobody is painting. Everything is checked again on the
 * server every action (item still in hand, still has paint, may build there), so a client can't
 * cheat by claiming to hold a tool it doesn't have.
 */
public final class HeldTools {
    private static final class Holding {
        final InteractionHand hand;
        int ticks;
        Holding(InteractionHand hand) { this.hand = hand; }
    }

    private static final Map<UUID, Holding> HOLDING = new HashMap<>();

    private HeldTools() {}

    /**
     * Client only: the first click of a press reached a held tool's own use, so the block or mob
     * under the cursor had no action of its own and painting may start. Set by the Fabric client
     * (fabric's use hooks are shared code that also runs on servers, so they can't name client
     * classes); NeoForge's client listens to its own events instead.
     */
    public static volatile Runnable clientClickPassed = () -> {};

    /** From the client's packet: the use button went down (active) or up. */
    public static void setHolding(ServerPlayer player, boolean active, InteractionHand hand) {
        if (!active) {
            stop(player);
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof HeldPaintTool tool) || !tool.canHold(player, hand, stack)) return;
        if (!tool.waitsOutCooldown() && player.getCooldowns().isOnCooldown(stack.getItem())) return; // just dipped
        Holding holding = new Holding(hand);
        HOLDING.put(player.getUUID(), holding);
        broadcast(player, true);
        act(player, holding); // first action right away
    }

    public static void stop(ServerPlayer player) {
        if (HOLDING.remove(player.getUUID()) != null) broadcast(player, false);
    }

    /** Called once per server tick. */
    public static void tick(MinecraftServer server) {
        if (HOLDING.isEmpty()) return;
        Iterator<Map.Entry<UUID, Holding>> it = HOLDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Holding> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Holding holding = entry.getValue();
            holding.ticks++;
            if (player == null || !player.isAlive() || !act(player, holding)) {
                it.remove();
                if (player != null) broadcast(player, false);
            }
        }
    }

    /** @return false when holding should end */
    private static boolean act(ServerPlayer player, Holding holding) {
        ItemStack stack = player.getItemInHand(holding.hand);
        if (!(stack.getItem() instanceof HeldPaintTool tool)) return false;
        if (tool.waitsOutCooldown() && player.getCooldowns().isOnCooldown(stack.getItem())) return tool.canHold(player, holding.hand, stack);
        int interval = Math.max(1, tool.heldInterval(player, stack));
        if (holding.ticks % interval != 0) return true;
        return tool.heldAct(player, holding.hand, stack);
    }

    public static boolean isHolding(ServerPlayer player) {
        return HOLDING.containsKey(player.getUUID());
    }

    /** Tells nearby players, so they can animate (the roller spins). */
    private static void broadcast(ServerPlayer player, boolean active) {
        Services.PLATFORM.sendToPlayersTrackingEntityAndSelf(player, new HeldToolStatePayload(player.getId(), active));
    }
}
