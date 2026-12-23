package com.sketano.prolificpainting.painting;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.platform.Services;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.MapColor;

/**
 * Painted blocks on maps (Nov 30, Sketano's friend: paint never changes the block, so maps didn't
 * see it). Called at the end of every {@code BlockState.getMapColor}: a painted block answers with
 * its dye's map color (the closest map color for paint that isn't a vanilla dye). Server side this
 * covers filled maps; client side it covers map mods that use vanilla map colors. Blocks that don't
 * show on maps (glass, air) stay hidden. Chunks without paint return right away.
 */
public final class PaintMapColors {
    private PaintMapColors() {}

    /** Client paint by world and position; set by the client side (stays "none" on a dedicated server). */
    public static volatile BiFunction<Level, BlockPos, PaintEntry> clientPaint = (level, pos) -> null;

    private static final Map<Integer, MapColor> NEAREST = new ConcurrentHashMap<>();

    public static MapColor apply(BlockState state, BlockGetter getter, BlockPos pos, MapColor original) {
        if (!PaintSettings.paintOnMaps || original == MapColor.NONE || !(getter instanceof Level level)) return original;
        PaintEntry paint;
        if (level instanceof ServerLevel server) {
            if (!server.getServer().isSameThread() || !server.isLoaded(pos)) return original;
            LevelChunk chunk = server.getChunkAt(pos);
            if (!Services.PLATFORM.hasPaintData(chunk)) return original;
            paint = Services.PLATFORM.getPaintData(chunk).get(pos);
        } else if (level.isClientSide()) {
            paint = clientPaint.apply(level, pos);
        } else {
            return original;
        }
        if (paint == null || !PaintFamilies.keepsPaint(paint.block(), state)) return original;
        if (!paint.covers(Direction.UP)) return original; // maps look down: only paint on top shows
        return mapColor(paint.color(Direction.UP));
    }

    /** A vanilla dye's own map color, or the nearest map color. */
    static MapColor mapColor(int rgb) {
        return NEAREST.computeIfAbsent(rgb & 0xFFFFFF, color -> {
            for (DyeColor dye : DyeColor.values()) {
                if ((dye.getTextureDiffuseColor() & 0xFFFFFF) == color) return dye.getMapColor();
            }
            MapColor best = MapColor.NONE;
            long bestDistance = Long.MAX_VALUE;
            for (int id = 1; id < 64; id++) {
                MapColor candidate = MapColor.byId(id);
                if (candidate == MapColor.NONE) continue;
                int dr = ((candidate.col >> 16) & 0xFF) - ((color >> 16) & 0xFF);
                int dg = ((candidate.col >> 8) & 0xFF) - ((color >> 8) & 0xFF);
                int db = (candidate.col & 0xFF) - (color & 0xFF);
                long distance = (long) dr * dr + (long) dg * dg + (long) db * db;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = candidate;
                }
            }
            return best;
        });
    }
}
