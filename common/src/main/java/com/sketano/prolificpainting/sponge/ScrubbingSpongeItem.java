package com.sketano.prolificpainting.sponge;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.splotch.EntityPainting;
import com.sketano.prolificpainting.tools.held.HeldPaintTool;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Scrubbing Sponge: hold right-click to scrub paint off whatever the crosshair moves over, one
 * block (or one mob) at a time. Unlike the vanilla wet sponge it's an item, so it never gets placed
 * by a click that missed the paint. A block painted by face loses only the face pointed at. It never dries out or wears down.
 *
 * Works like the other held tools (see HeldTools): blocks and mobs with their own right-click action
 * get the first click of a press; sneak to always scrub. All aiming and permission checks happen on
 * the server.
 */
public class ScrubbingSpongeItem extends Item implements HeldPaintTool {
    public ScrubbingSpongeItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canHold(Player player, InteractionHand hand, ItemStack stack) {
        // It never runs out, so from the off hand it would take every right-click away from the main
        // hand (eating, bows, placing). There it only works when the main hand is empty.
        return PaintSettings.scrubbingSpongeEnabled
                && (hand == InteractionHand.MAIN_HAND || player.getMainHandItem().isEmpty());
    }

    @Override
    public int heldInterval(ServerPlayer player, ItemStack stack) {
        return PaintSettings.scrubbingSpongeInterval;
    }

    @Override
    public boolean heldAct(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        // A mob or player under the crosshair is scrubbed instead of the block behind it.
        if (PaintSettings.entityPaintEnabled) {
            var mob = EntityPainting.target(player, 0);
            if (mob != null) {
                EntityPainting.scrub(player, (LivingEntity) mob.getEntity());
                return true;
            }
        }
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0f, false);
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            ServerLevel level = player.serverLevel();
            var pos = blockHit.getBlockPos();
            if (PaintManager.isPainted(level, pos) && PaintInteractions.canEditRemotely(player, level, pos) && PaintManager.clearFace(level, pos, blockHit.getDirection())) {
                PaintInteractions.scrubEffects(level, pos, blockHit.getDirection());
            }
        }
        return true; // keeps going until the button is released; nothing runs out
    }

    @Override
    public boolean dipsInContainers() {
        return false; // never dipped or washed, so it scrubs painted cauldrons and buckets like any block
    }

    // Vanilla clicks are swallowed, so they don't fall through to an item in the other hand
    // (the scrubbing itself is driven by HeldTools).

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return canHold(player, hand, stack) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        return player != null && canHold(player, context.getHand(), context.getItemInHand()) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.prolificpainting.scrubbing_sponge").withStyle(ChatFormatting.DARK_GRAY));
    }
}
