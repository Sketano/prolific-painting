package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.tools.held.HeldPaintTool;

import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.network.HoldToolPayload;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Client side of "hold the button to keep painting": watches the use key each tick and tells the
 * server only when holding starts or stops. Also remembers which players are holding (from the
 * server) so animations like the roller spin can play for everyone.
 *
 * <p>Each press starts with one normal right-click when it lands on a block, so blocks with their
 * own action (doors, chests, Create's deployer...) get it, and so do mobs (trading, leashing...):
 * if the block or mob takes the click, the press stays a normal click. If it reaches the item
 * ({@link #clickPassed}), painting starts and keeps going for the rest of the press, even over
 * doors. Sneaking skips straight to painting.
 */
public final class HeldToolClient {
    /** Set by the loader: sends a payload to the server. */
    public static volatile Consumer<CustomPacketPayload> sendToServer = payload -> {};

    private static final IntSet HOLDING_ENTITIES = new IntOpenHashSet();
    private static boolean sentActive;

    /** What the current press of the use key turned into. */
    private enum Press { NONE, PROBING, PAINT, BLOCKED }

    private static Press press = Press.NONE;

    private HeldToolClient() {}

    /** Called every client tick. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            sentActive = false;
            HOLDING_ENTITIES.clear();
            return;
        }
        bopOnShot(mc, player);
        boolean down = mc.screen == null && mc.options.keyUse.isDown();
        if (!down) press = Press.NONE;
        else if (press == Press.PROBING) press = Press.BLOCKED; // the block took the click
        InteractionHand hand = down && press == Press.PAINT ? holdingHand(player) : null;
        boolean active = hand != null;
        if (active != sentActive) {
            sentActive = active;
            sendToServer.accept(new HoldToolPayload(active, hand == null || hand == InteractionHand.MAIN_HAND));
            if (active) HOLDING_ENTITIES.add(player.getId()); else HOLDING_ENTITIES.remove(player.getId());
        }
    }

    /** Gun cooldown seen last tick, per hand: a new cooldown means a shot was just fired. */
    private static final boolean[] GUN_COOLING = new boolean[2];

    /**
     * Each paint gun shot dips the gun in first person and brings it back up (the "bop" an ender pearl
     * gives), started when the shot's cooldown begins. Client option animatePaintGun.
     */
    private static void bopOnShot(Minecraft mc, LocalPlayer player) {
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(h);
            boolean cooling = stack.is(com.sketano.prolificpainting.ModContent.paintGun.get()) && player.getCooldowns().isOnCooldown(stack.getItem());
            int i = h.ordinal();
            if (cooling && !GUN_COOLING[i] && com.sketano.prolificpainting.PaintSettings.animatePaintGun) mc.gameRenderer.itemInHandRenderer.itemUsed(h);
            GUN_COOLING[i] = cooling;
        }
    }

    /**
     * The hand whose held paint tool would act right now, or null. Null while looking at a paint
     * cauldron, water cauldron or placed paint bucket: that click dips or washes the tool instead.
     */
    @org.jetbrains.annotations.Nullable
    public static InteractionHand holdingHand(LocalPlayer player) {
        if (player.isSpectator()) return null;
        if (Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && PaintInteractions.isDipContainer(player.level().getBlockState(hit.getBlockPos()))) {
            return null;
        }
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(h);
            if (stack.getItem() instanceof HeldPaintTool tool && tool.canHold(player, h, stack)
                    && (tool.waitsOutCooldown() || !player.getCooldowns().isOnCooldown(stack.getItem()))) return h; // not right after a dip
        }
        return null;
    }

    /**
     * Called when the use key fires (on press, then every 4 ticks while held). True = skip vanilla's
     * click: a held tool does the work (vanilla would "use" the item every 4 ticks, replaying the
     * hand's lower-and-raise animation).
     */
    public static boolean onUseKey() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return false;
        InteractionHand hand = holdingHand(player);
        switch (press) {
            case PAINT:
                return hand != null;
            case PROBING:
            case BLOCKED:
                return false; // a normal click on a block with its own action, like vanilla
            default:
                if (hand == null) return false;
                boolean onBlock = mc.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK;
                if (!onBlock && com.sketano.prolificpainting.tools.PaintTools.switchesPalette(player, hand)) return false; // palette switch
                boolean onTarget = mc.hitResult != null && (mc.hitResult.getType() == HitResult.Type.BLOCK || mc.hitResult.getType() == HitResult.Type.ENTITY);
                if (onTarget && !player.isSecondaryUseActive()) {
                    press = Press.PROBING; // let this click reach the block or mob first
                    return false;
                }
                press = Press.PAINT;
                return true;
        }
    }

    /** The first click of a press reached the held tool: the block or mob had no action of its own. */
    public static void clickPassed() {
        if (press == Press.PROBING) press = Press.PAINT;
    }

    /** From the server: someone started/stopped holding a tool. */
    public static void setHolding(int entityId, boolean active) {
        if (active) HOLDING_ENTITIES.add(entityId); else HOLDING_ENTITIES.remove(entityId);
    }

    public static boolean isHolding(Entity entity) {
        return HOLDING_ENTITIES.contains(entity.getId());
    }
}
