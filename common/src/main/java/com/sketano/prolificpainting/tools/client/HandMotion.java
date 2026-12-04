package com.sketano.prolificpainting.tools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.HeldToolClient;
import com.sketano.prolificpainting.gun.PaintGunItem;
import com.sketano.prolificpainting.palette.PaletteContents;
import com.sketano.prolificpainting.roller.client.RollerSpin;
import com.sketano.prolificpainting.sponge.client.ScrubBob;
import com.sketano.prolificpainting.spray.client.SprayPush;
import com.sketano.prolificpainting.tools.PaintTools;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * First-person motion of paint tools in your own hands (Plans §1, Fabric Step 5), shared by both
 * loaders: the brush dabs on each stroke, the roller pushes out and strokes back and forth while
 * rolling, the spray can rattles and sputters (timed by SprayPush), the paint gun kicks back on each
 * shot or trembles with Spray, the palette is held tilted toward you in the off hand and lifts while
 * a tool is in the main hand, and any tool dips when it's filled. The Scrubbing Sponge's scrub
 * (ScrubBob) is drawn from here too, so there is one hook for all of it.
 *
 * Updated once per client tick and interpolated when drawn, like the roller spin. Only the local
 * player's hands: other players see the third-person arm poses (ToolPoses). Drawn by
 * mixin/ItemInHandRendererMixin on both loaders. Each tool has its own client option.
 */
public final class HandMotion {
    /** Dip (any tool or palette): down and tipped forward, then back up. */
    private static final int DIP_TICKS = 8;
    private static final float DIP_DEPTH = 0.12f, DIP_TILT = 20f;
    /** Brush dab: a short push forward. */
    private static final int DAB_TICKS = 4;
    private static final float DAB_REACH = 0.1f, DAB_TILT = 10f;
    /** Paint gun recoil: back and up with the muzzle tipping up. The first quarter kicks, the rest eases back. */
    private static final int RECOIL_TICKS = 4;
    private static final float RECOIL_BACK = 0.08f, RECOIL_UP = 0.03f, RECOIL_TILT = 12f, RECOIL_KICK_SHARE = 0.25f;
    /** Paint gun with Spray: a light constant tremble (size in blocks, wobble speeds per tick). */
    private static final float TREMBLE_SIZE = 0.006f, TREMBLE_SPEED_X = 2.3f, TREMBLE_SPEED_Y = 3.1f;
    /** Roller: how far the arm pushes out while rolling, and the back-and-forth stroke on top. */
    private static final float ROLLER_REACH = 0.06f, ROLLER_STROKE = 0.025f;
    /** Palette in the off hand: tilt toward you (degrees), lift while a tool is in the main hand, bump on switching paint. */
    private static final float PALETTE_TILT = 15f, PALETTE_LIFT = 0.08f;
    private static final int BUMP_TICKS = 5;
    private static final float BUMP_HEIGHT = 0.03f;
    /** How quickly the palette lift and gun tremble follow their target each tick (0-1). */
    private static final float EASE = 0.3f;
    private static final float STOPPED = 0.01f;

    /** A one-off motion: runs for a fixed number of ticks after it's started. */
    private static final class Pulse {
        private final int ticks;
        private int age = -1;

        Pulse(int ticks) {
            this.ticks = ticks;
        }

        void start() {
            age = 0;
        }

        void tick() {
            if (age >= 0 && ++age >= ticks) age = -1;
        }

        void stop() {
            age = -1;
        }

        /** How far through it is (0-1), or -1 when not running. */
        float progress(float partialTick) {
            if (age < 0) return -1f;
            float t = (age + partialTick) / ticks;
            return t >= 1f ? -1f : t;
        }

        /** Out and back as a smooth arc: 0, up to 1 halfway, back to 0. */
        float arc(float partialTick) {
            float t = progress(partialTick);
            return t < 0f ? 0f : Mth.sin(t * Mth.PI);
        }
    }

    /** Motion state of one of the local player's hands. */
    private static final class Hand {
        final Pulse dip = new Pulse(DIP_TICKS), dab = new Pulse(DAB_TICKS), recoil = new Pulse(RECOIL_TICKS), bump = new Pulse(BUMP_TICKS);
        float tremble, previousTremble, lift, previousLift;
        boolean gunCooling;
        int paletteSlot = -1;
        Item item;

        void reset(Item newItem) {
            dip.stop();
            dab.stop();
            recoil.stop();
            bump.stop();
            tremble = previousTremble = lift = previousLift = 0f;
            gunCooling = false;
            paletteSlot = -1;
            item = newItem;
        }
    }

    private static final Hand[] HANDS = {new Hand(), new Hand()};

    private HandMotion() {}

    /** Called every client tick. */
    public static void tick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            for (Hand h : HANDS) h.reset(null);
            return;
        }
        boolean working = HeldToolClient.isHolding(player);
        for (InteractionHand hand : InteractionHand.values()) {
            Hand h = HANDS[hand.ordinal()];
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() != h.item) h.reset(stack.getItem()); // switched item: drop what the old one was doing
            h.dip.tick();
            h.dab.tick();
            h.recoil.tick();
            h.bump.tick();

            // Paint gun: a new cooldown while firing is a shot (single shots are paced by the cooldown).
            // Replaces the "bop" (vanilla's re-equip dip) each shot used to give, Nov 30.
            boolean gun = stack.is(ModContent.paintGun.get());
            boolean cooling = gun && player.getCooldowns().isOnCooldown(stack.getItem());
            if (cooling && !h.gunCooling && working && PaintSettings.animatePaintGun) h.recoil.start();
            h.gunCooling = cooling;
            h.previousTremble = h.tremble;
            h.tremble = ease(h.tremble, gun && working && PaintSettings.animatePaintGun && hasSpray(stack));

            // Palette in the off hand.
            boolean palette = hand == InteractionHand.OFF_HAND && stack.is(ModContent.palette.get());
            h.previousLift = h.lift;
            h.lift = ease(h.lift, palette && PaintSettings.animatePalette && PaintTools.isTool(player.getMainHandItem()));
            if (palette) {
                int slot = stack.getOrDefault(ModContent.paletteContents.get(), PaletteContents.EMPTY).selected();
                if (h.paletteSlot >= 0 && slot != h.paletteSlot && PaintSettings.animatePalette) h.bump.start();
                h.paletteSlot = slot;
            }
        }
    }

    private static float ease(float value, boolean on) {
        value += ((on ? 1f : 0f) - value) * EASE;
        return !on && value < STOPPED ? 0f : value;
    }

    private static boolean hasSpray(ItemStack stack) {
        for (Holder<Enchantment> enchantment : stack.getEnchantments().keySet()) {
            if (enchantment.is(PaintGunItem.SPRAY)) return true;
        }
        return false;
    }

    /** From the shared dip code (client side): the local player filled a tool or palette. */
    public static void dipped(Player player, ItemStack stack, int color) {
        InteractionHand hand = handHolding(player, stack);
        if (hand == null) return;
        if (PaintSettings.animateDipping) HANDS[hand.ordinal()].dip.start();
        if (stack.is(Items.BRUSH) && PaintSettings.animateBrush) BrushDrip.start(hand, color);
    }

    /** From the shared brush code (client side): the local player's brush painted something. */
    public static void brushStroke(Player player, InteractionHand hand) {
        if (player == Minecraft.getInstance().player && PaintSettings.animateBrush) HANDS[hand.ordinal()].dab.start();
    }

    private static InteractionHand handHolding(Player player, ItemStack stack) {
        if (player != Minecraft.getInstance().player) return null;
        if (player.getMainHandItem() == stack) return InteractionHand.MAIN_HAND;
        if (player.getOffhandItem() == stack) return InteractionHand.OFF_HAND;
        return null;
    }

    /**
     * Moves the item about to be drawn in the local player's hand. Called right before vanilla draws
     * it, with the hand already placed. Every frame for every held item: anything that isn't one of
     * our tools returns after an item check, and nothing is allocated.
     */
    public static void apply(PoseStack pose, Player player, InteractionHand hand, ItemStack stack, float partialTick) {
        if (stack.isEmpty()) return;
        if (stack.is(ModContent.scrubbingSponge.get())) {
            float offset = ScrubBob.offset(partialTick);
            if (offset != 0f) pose.translate(0f, offset, 0f);
            return;
        }
        boolean palette = stack.is(ModContent.palette.get());
        if (!palette && !PaintTools.isTool(stack)) return;
        Hand h = HANDS[hand.ordinal()];

        float dip = h.dip.arc(partialTick);
        if (dip != 0f) {
            pose.translate(0f, -DIP_DEPTH * dip, 0f);
            pose.mulPose(Axis.XP.rotationDegrees(-DIP_TILT * dip));
        }

        if (palette) {
            if (hand != InteractionHand.OFF_HAND || !PaintSettings.animatePalette) return;
            float lift = Mth.lerp(partialTick, h.previousLift, h.lift);
            pose.translate(0f, PALETTE_LIFT * lift + BUMP_HEIGHT * h.bump.arc(partialTick), 0f);
            pose.mulPose(Axis.XP.rotationDegrees(PALETTE_TILT)); // top toward you
        } else if (stack.is(Items.BRUSH)) {
            float dab = h.dab.arc(partialTick);
            if (dab != 0f) {
                pose.translate(0f, 0f, -DAB_REACH * dab);
                pose.mulPose(Axis.XP.rotationDegrees(-DAB_TILT * dab));
            }
        } else if (stack.is(ModContent.paintRoller.get())) {
            if (!PaintSettings.animateRoller) return;
            // Pushes out as rolling starts (a bow draw in reverse); strokes faster the faster it spins.
            float reach = Math.min(RollerSpin.effort(stack, partialTick), 1f);
            if (reach > 0f) {
                float stroke = Mth.sin(RollerSpin.angle(stack, partialTick) * Mth.DEG_TO_RAD) * ROLLER_STROKE;
                pose.translate(0f, 0f, (-ROLLER_REACH + stroke) * reach);
            }
        } else if (stack.is(ModContent.sprayCan.get())) {
            float shake = SprayPush.shake(stack, partialTick);
            if (shake != 0f) pose.translate(shake, 0f, 0f);
        } else if (stack.is(ModContent.paintGun.get())) {
            float t = h.recoil.progress(partialTick);
            if (t >= 0f) {
                float kick = t < RECOIL_KICK_SHARE ? t / RECOIL_KICK_SHARE : 1f - (t - RECOIL_KICK_SHARE) / (1f - RECOIL_KICK_SHARE);
                kick *= kick;
                pose.translate(0f, RECOIL_UP * kick, RECOIL_BACK * kick);
                pose.mulPose(Axis.XP.rotationDegrees(RECOIL_TILT * kick)); // muzzle up
            }
            float tremble = Mth.lerp(partialTick, h.previousTremble, h.tremble);
            if (tremble > 0f) {
                float time = player.tickCount + partialTick;
                pose.translate(Mth.sin(time * TREMBLE_SPEED_X) * TREMBLE_SIZE * tremble,
                        Mth.cos(time * TREMBLE_SPEED_Y) * TREMBLE_SIZE * tremble, 0f);
            }
        }
    }
}
