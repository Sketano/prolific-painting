package com.sketano.prolificpainting.roller;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.painting.PaintSync;
import com.sketano.prolificpainting.tools.PaintTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Paints a square patch of a surface, centered on the clicked block (3×3 by default). Only blocks
 * whose face on that side is actually exposed get paint, so rolling a wall doesn't paint the blocks
 * behind a corner. Uses one stroke per block that actually changes; stops when the paint runs out.
 */
public final class RollerPainting {
    private RollerPainting() {}

    /** @return how many blocks were painted */
    public static int paintPatch(ServerLevel level, Player player, BlockPos center, Direction face, PaintTools.Source source) {
        int radius = PaintSettings.rollerRadius;
        Direction u = axisU(face), v = axisV(face);
        int painted = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos front = new BlockPos.MutableBlockPos();
        try (PaintSync.Group ignored = PaintSync.group(level)) { // the whole stroke is one update for players
            for (int a = -radius; a <= radius; a++) {
                for (int b = -radius; b <= radius; b++) {
                    if (painted >= source.available()) break;
                    pos.set(center).move(u, a).move(v, b);
                    if (!level.isLoaded(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) continue;
                    front.setWithOffset(pos, face);
                    // The clicked block always counts; others only if their face is visible on this side.
                    boolean exposed = (a == 0 && b == 0) || !level.getBlockState(front).isSolidRender(level, front);
                    if (!exposed || !PaintInteractions.canEditRemotely(player, level, pos)) continue;
                    if (PaintManager.paint(level, pos.immutable(), source.paint().color(), source.paint().glow())) painted++;
                }
            }
        }
        if (painted > 0) {
            source.use(painted);
            com.sketano.prolificpainting.advancement.PaintAdvancements.painted(player);
            level.playSound(null, center, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.7f, 1.4f);
            var at = center.getCenter().relative(face, 0.52);
            level.sendParticles(PaintInteractions.dust(source.paint().color()), at.x, at.y, at.z, 4 + painted * 2,
                    radius + 0.3, radius + 0.3, radius + 0.3, 0);
        }
        return painted;
    }

    /** Two directions spanning the plane of a face. */
    private static Direction axisU(Direction face) {
        return face.getAxis() == Direction.Axis.X ? Direction.UP : Direction.EAST;
    }

    private static Direction axisV(Direction face) {
        return face.getAxis() == Direction.Axis.Z ? Direction.UP : Direction.SOUTH;
    }
}
