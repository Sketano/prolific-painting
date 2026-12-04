package com.sketano.prolificpainting.spray;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.tools.PaintTools;
import com.sketano.prolificpainting.tools.PaintTooltips;
import com.sketano.prolificpainting.tools.held.HeldPaintTool;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * PLACEHOLDER spray can: fill it in a paint cauldron, then hold the use button to spray a steady
 * stream of paint blobs (first one instantly) that paint whole blocks and splotch mobs. The planned
 * version sprays 3×3 pixels; that waits for per-pixel painting.
 */
public class SprayCanItem extends Item implements HeldPaintTool {
    private static final float SHOT_SPEED = 1.5f;
    private static final float SHOT_SPREAD = 1.0f;
    private static final float NO_DAMAGE = 0f;

    public SprayCanItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canHold(Player player, InteractionHand hand, ItemStack stack) {
        return PaintSettings.sprayCanEnabled && PaintTools.source(player, hand) != null;
    }

    @Override
    public int heldInterval(ServerPlayer player, ItemStack stack) {
        return PaintSettings.sprayInterval;
    }

    @Override
    public boolean heldAct(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        PaintTools.Source source = PaintTools.source(player, hand);
        if (source == null) return false;
        // No per-shot sound: the hiss is a looping client sound (SprayLoopSound).
        PaintShooting.fire(player, source, SHOT_SPEED, SHOT_SPREAD, NO_DAMAGE, null, 0f, 1f);
        return true;
    }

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
        PaintTooltips.appendLoad(stack, tooltip, "tooltip.prolificpainting.spray_can.dip");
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
