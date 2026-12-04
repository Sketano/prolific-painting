package com.sketano.prolificpainting.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Animation state for a held tool, kept per player and hand instead of per item copy.
 *
 * Why: in survival every stroke or shot uses paint, and the server sends the client a fresh copy of
 * the item each time. State keyed by the item copy started over on every use, so the animation kept
 * restarting. Renderers only get the item, so a weak item → state shortcut is kept as well and
 * refreshed when a new copy shows up in a player's hand.
 */
public final class HandAnimationStates<S> {
    private final Supplier<S> factory;
    private final Map<UUID, Object[]> byPlayer = new HashMap<>();
    private final Map<ItemStack, S> byStack = new WeakHashMap<>();

    public HandAnimationStates(Supplier<S> factory) {
        this.factory = factory;
    }

    /** The state for this player's hand, created if {@code create}. Also links the held copy to it. */
    @Nullable
    @SuppressWarnings("unchecked")
    public S get(Player player, InteractionHand hand, ItemStack held, boolean create) {
        Object[] hands = byPlayer.get(player.getUUID());
        S state = hands == null ? null : (S) hands[hand.ordinal()];
        if (state == null) {
            if (!create) return null;
            if (hands == null) byPlayer.put(player.getUUID(), hands = new Object[InteractionHand.values().length]);
            hands[hand.ordinal()] = state = factory.get();
        }
        byStack.put(held, state);
        return state;
    }

    /** Forgets a hand once its animation has come to rest. */
    public void remove(Player player, InteractionHand hand) {
        Object[] hands = byPlayer.get(player.getUUID());
        if (hands == null) return;
        hands[hand.ordinal()] = null;
        if (hands[0] == null && hands[1] == null) byPlayer.remove(player.getUUID());
    }

    /**
     * The state to draw this item with. A new copy that arrived since the last client tick is found
     * by looking at who holds it, so the animation doesn't blink back for a frame.
     */
    @Nullable
    @SuppressWarnings("unchecked")
    public S forRender(ItemStack stack) {
        S state = byStack.get(stack);
        if (state != null || byPlayer.isEmpty()) return state;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return null;
        for (Player player : level.players()) {
            Object[] hands = byPlayer.get(player.getUUID());
            if (hands == null) continue;
            for (InteractionHand hand : InteractionHand.values()) {
                if (hands[hand.ordinal()] != null && player.getItemInHand(hand) == stack) {
                    state = (S) hands[hand.ordinal()];
                    byStack.put(stack, state);
                    return state;
                }
            }
        }
        return null;
    }

    /** Drops everything (leaving a world). */
    public void clear() {
        byPlayer.clear();
        byStack.clear();
    }

    /** Drops players that are no longer in the world. */
    public void prune(ClientLevel level) {
        if (byPlayer.isEmpty()) return;
        byPlayer.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
    }
}
