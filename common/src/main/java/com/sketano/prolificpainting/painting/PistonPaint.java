package com.sketano.prolificpainting.painting;

import com.sketano.prolificpainting.network.MovingPaintPayload;
import com.sketano.prolificpainting.platform.Services;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Paint survives vanilla pistons (Sketano, Dec 4):
 * <ul>
 * <li>A painted piston keeps its paint while it moves, and its head wears the same paint (GitHub #2:
 * the head came out unpainted, and the base lost its paint on retracting).</li>
 * <li>Blocks a piston pushes, or a sticky piston pulls, keep their paint where they land. Blocks it
 * breaks (flowers, torches...) lose it, like any broken block.</li>
 * </ul>
 *
 * Why this is needed: while blocks move, vanilla swaps them for its "moving piston" stand-in for a
 * couple of ticks. The keep-paint rule drops paint on that stand-in on purpose (see
 * {@link PaintFamilies}), so the paint is remembered and put back when the real block arrives.
 *
 * How the moved blocks are found: everything a piston moves goes one step in the same direction, all
 * inside one call between the loader's "piston starts" and "piston moved" events. Paint dropped in
 * that window is noted by its old spot; when the move succeeds, it waits one step further on for the
 * same kind of block to land. (Predicting the structure up front doesn't work for sticky pistons:
 * vanilla removes the head first, so before that the pull looks blocked.)
 *
 * On the way, players' games draw the paint from {@link MovingPaintPayload}.
 *
 * Server thread only. Costs nothing unless paint is involved: dropped paint is only noted during a
 * piston move, and the block-change hook only reports here while {@link #watching()} is true (a few
 * ticks after a painted block moved).
 */
public final class PistonPaint {
    private PistonPaint() {}

    /**
     * How long a remembered paint waits for its block. A piston normally finishes in 2 ticks; the
     * margin covers a lagging server. Afterwards the paint is forgotten, so a piston that was broken
     * mid-move never paints a later block.
     */
    private static final int WAIT_TICKS = 10;

    /** Paint waiting for a block of a given kind to land on a spot. */
    private record Waiting(Block block, PaintEntry paint, long until) {}

    private static final Map<ServerLevel, Long2ObjectMap<Waiting>> WAITING = new IdentityHashMap<>();

    /** The piston move in progress (between the two events), or null. */
    private static ServerLevel movingLevel;
    private static Direction movingDirection;
    /** The moving piston's own base and head spots (handled above, not as moved blocks). */
    private static long movingBase, movingHead;
    /** Paint dropped during the move in progress, by old spot. */
    private static final Long2ObjectMap<PaintEntry> DROPPED = new Long2ObjectOpenHashMap<>();

    /** True while block changes need reporting to {@link #onBlockChanged}. */
    public static boolean watching() {
        return !WAITING.isEmpty();
    }

    /** What the move in progress carries, for players' games to draw on the way. The same paint that waits to land. */
    private static final List<MovingPaintPayload.Moved> MOVED = new ArrayList<>();

    /**
     * The loader's "a piston is about to move" event (before anything changes).
     *
     * @param pos       the piston base
     * @param facing    the way the piston faces
     * @param extending true when extending, false when retracting
     */
    public static void onPistonMove(ServerLevel level, BlockPos pos, Direction facing, boolean extending) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PistonBaseBlock)) return;
        MOVED.clear(); // left over if the move before this one failed
        long until = level.getGameTime() + WAIT_TICKS;
        PaintEntry paint = PaintManager.get(level, pos);
        if (paint != null) {
            if (extending) {
                // The base stays put (only its "extended" state changes), the head appears in front.
                wait(level, pos.relative(facing), Blocks.PISTON_HEAD, paint, until);
            } else {
                // The base turns into the moving stand-in and comes back as itself.
                wait(level, pos, state.getBlock(), paint, until);
            }
        }
        // Start noting dropped paint. Blocks move away from an extending piston, toward a retracting one.
        movingLevel = level;
        movingDirection = extending ? facing : facing.getOpposite();
        movingBase = pos.asLong();
        movingHead = pos.relative(facing).asLong();
        DROPPED.clear();
    }

    /** From PaintManager: paint was dropped at this spot (its block changed into something else). */
    static void onPaintRemoved(ServerLevel level, BlockPos pos, PaintEntry entry) {
        if (movingLevel != level) return;
        long at = pos.asLong();
        // The piston's own base and head aren't moved blocks: the head is removed, and the base's paint
        // is already waiting for it (a head's paint aimed back at the base spot overwrote it).
        if (at == movingBase || (at == movingHead && entry.block() == Blocks.PISTON_HEAD)) return;
        DROPPED.put(at, entry);
    }

    /**
     * The loader's "a piston has moved" event (only fires when the move happened).
     *
     * @param pos the piston base
     */
    public static void onPistonMoved(ServerLevel level, BlockPos pos) {
        if (movingLevel == level && !DROPPED.isEmpty()) {
            long until = level.getGameTime() + WAIT_TICKS;
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (Long2ObjectMap.Entry<PaintEntry> e : DROPPED.long2ObjectEntrySet()) {
                at.set(e.getLongKey()).move(movingDirection);
                PaintEntry paint = e.getValue();
                // Waits for the same kind of block only: a broken block's spot never gets its paint.
                wait(level, at, paint.block(), paint, until);
            }
        }
        // Players near the piston get this before vanilla's own message that it moved.
        if (movingLevel == level && !MOVED.isEmpty()) {
            Services.PLATFORM.sendToPlayersTrackingChunk(level, new ChunkPos(pos), new MovingPaintPayload(List.copyOf(MOVED)));
        }
        endMove();
    }

    private static void endMove() {
        movingLevel = null;
        movingDirection = null;
        DROPPED.clear();
        MOVED.clear();
    }

    private static void wait(ServerLevel level, BlockPos at, Block block, PaintEntry paint, long until) {
        WAITING.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>())
                .put(at.asLong(), new Waiting(block, paint, until));
        MOVED.add(new MovingPaintPayload.Moved(at.immutable(), paint.coat()));
    }

    /** From the chunk-level block hook, only while {@link #watching()}. */
    public static void onBlockChanged(ServerLevel level, BlockPos pos, BlockState state) {
        Long2ObjectMap<Waiting> waiting = WAITING.get(level);
        if (waiting == null) return;
        Waiting w = waiting.get(pos.asLong());
        if (w == null || state.getBlock() != w.block()) return;
        waiting.remove(pos.asLong());
        if (waiting.isEmpty()) WAITING.remove(level);
        PaintManager.place(level, pos.immutable(), w.paint());
    }

    /** End of every server tick: forget paint whose block never arrived, and any unfinished move. */
    public static void tick() {
        if (movingLevel != null) endMove(); // a move that was cancelled or failed never reports back
        if (WAITING.isEmpty()) return;
        Iterator<Map.Entry<ServerLevel, Long2ObjectMap<Waiting>>> levels = WAITING.entrySet().iterator();
        while (levels.hasNext()) {
            Map.Entry<ServerLevel, Long2ObjectMap<Waiting>> e = levels.next();
            long now = e.getKey().getGameTime();
            e.getValue().values().removeIf(w -> w.until() < now);
            if (e.getValue().isEmpty()) levels.remove();
        }
    }

    /** Server stopped: forget levels. */
    public static void clear() {
        WAITING.clear();
        endMove();
    }
}
