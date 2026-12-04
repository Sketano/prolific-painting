package com.sketano.prolificpainting.neoforge;

import com.sketano.prolificpainting.painted.PaintedBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** NeoForge hooks for painted block items (placing, Silk Touch drops). No Mixins needed. */
final class PaintedBlockEvents {
    private PaintedBlockEvents() {}

    static void register() {
        // Lowest priority and skipped if cancelled: only paint blocks that really got placed
        // (after claim mods etc. had their say).
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.EntityPlaceEvent event) -> {
            if (NeoForgePlatformHelper.firingClaimCheck) return; // our own permission check, not a real placement
            if (!(event.getEntity() instanceof Player player) || !(event.getLevel() instanceof ServerLevel level)) return;
            List<BlockPos> positions = event instanceof BlockEvent.EntityMultiPlaceEvent multi
                    ? multi.getReplacedBlockSnapshots().stream().map(BlockSnapshot::getPos).toList()
                    : List.of(event.getPos());
            PaintedBlocks.onPlaced(player, level, positions, event.getPlacedBlock());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (event.getLevel() instanceof ServerLevel level) PaintedBlocks.onBreaking(level, event.getPos());
        });
        NeoForge.EVENT_BUS.addListener((BlockDropsEvent event) ->
                PaintedBlocks.onDrops(event.getLevel(), event.getPos(), event.getState(), event.getDrops(), event.getTool()));
    }
}
