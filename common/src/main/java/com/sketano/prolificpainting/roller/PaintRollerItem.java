package com.sketano.prolificpainting.roller;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.tools.PaintTools;
import com.sketano.prolificpainting.tools.PaintTooltips;
import com.sketano.prolificpainting.tools.held.HeldPaintTool;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Paint roller: dip it like a brush; it paints a 3×3 patch and reaches further than your arm.
 * Hold the use button and it keeps painting whatever you look at (see HeldTools), without slowing
 * you down. All aiming is done on the server, so the range can't be faked.
 */
public class PaintRollerItem extends Item implements HeldPaintTool {
    public PaintRollerItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canHold(Player player, InteractionHand hand, ItemStack stack) {
        return PaintSettings.rollerEnabled && PaintTools.source(player, hand) != null;
    }

    @Override
    public int heldInterval(ServerPlayer player, ItemStack stack) {
        return PaintSettings.rollerInterval;
    }

    @Override
    public boolean heldAct(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        PaintTools.Source source = PaintTools.source(player, hand);
        if (source == null) return false;
        // A mob or player under the roller gets a splotch per stroke (closer than any block behind it).
        if (PaintSettings.entityPaintEnabled) {
            var mob = com.sketano.prolificpainting.splotch.EntityPainting.target(player, PaintSettings.rollerBonusReach);
            if (mob != null) {
                com.sketano.prolificpainting.splotch.EntityPainting.paint(player, (net.minecraft.world.entity.LivingEntity) mob.getEntity(), mob.getLocation(), source);
                return true;
            }
        }
        HitResult hit = player.pick(player.blockInteractionRange() + PaintSettings.rollerBonusReach, 1.0f, false);
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            RollerPainting.paintPatch(player.serverLevel(), player, blockHit.getBlockPos(), blockHit.getDirection(), source);
        }
        return true;
    }

    // Vanilla clicks are swallowed while the roller has paint, so they don't fall through to the
    // block or to an item in the other hand (the painting itself is driven by HeldTools).

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (PaintTools.switchesPalette(player, hand)) return InteractionResultHolder.pass(stack); // let the palette switch
        return canHold(player, hand, stack) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        return player != null && canHold(player, context.getHand(), context.getItemInHand()) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PaintTooltips.appendLoad(stack, tooltip, "tooltip.prolificpainting.roller.dip");
    }

    /**
     * Paint amounts change with every stroke; that alone shouldn't replay the "switched item"
     * animation (the tool would keep dipping out of view while in use). Loader hook: NeoForge's
     * IItemExtension method of the same name; Fabric's equivalent goes in its own module.
     */
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return PaintTools.reequips(oldStack, newStack, slotChanged);
    }
}
