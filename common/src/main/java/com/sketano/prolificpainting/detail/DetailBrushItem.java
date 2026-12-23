package com.sketano.prolificpainting.detail;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.advancement.PaintAdvancements;
import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.tools.PaintTools;
import com.sketano.prolificpainting.tools.PaintTooltips;
import com.sketano.prolificpainting.tools.ToolEvents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Detail Brush: paints the one block face you click and leaves the rest of the block alone. Dipped,
 * washed and fed from a palette or bucket like the regular brush (see PaintTools). Blocks that can't
 * have separate faces (doors, chests, plants...) are painted whole. Does nothing to mobs.
 *
 * <p>Vanilla only calls {@link #useOn} when the block had no right-click action of its own (or the
 * player is sneaking), and after claim mods had their say, so neither needs handling here.
 */
public class DetailBrushItem extends Item {
    public DetailBrushItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (!PaintSettings.detailBrushEnabled || player == null) return InteractionResult.PASS;
        PaintTools.Source source = PaintTools.source(player, context.getHand());
        if (source == null) return InteractionResult.PASS;

        Level level = context.getLevel();
        if (level instanceof ServerLevel server) paint(server, player, context, source);
        else ToolEvents.clientBrushStroke.accept(player, context.getHand()); // first-person dab
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void paint(ServerLevel level, Player player, UseOnContext context, PaintTools.Source source) {
        BlockPos pos = context.getClickedPos();
        int color = source.paint().color();
        if (!PaintInteractions.canEdit(player, level, pos)
                || !PaintManager.paintFace(level, pos, context.getClickedFace(), color, source.paint().glow())) return;
        PaintInteractions.paintEffects(level, pos, context.getClickedFace(), color);
        source.use(1);
        PaintAdvancements.painted(player);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PaintTooltips.appendLoad(stack, tooltip, "tooltip.prolificpainting.detail_brush.dip");
    }
}
