package com.sketano.prolificpainting.painting;

import com.sketano.prolificpainting.network.ChunkPaintPayload;
import com.sketano.prolificpainting.network.PaintChangePayload;
import com.sketano.prolificpainting.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Server-side painting rules. Everything here runs on the server thread. */
public final class PaintManager {
    private PaintManager() {}

    /**
     * Paints a block, plus the other half of two-part blocks (doors, tall plants, beds).
     * @return true if any paint actually changed
     */
    /**
     * Told whenever paint in a chunk changes (server thread). Used by optional integrations such as
     * Distant Horizons; does nothing unless one is installed.
     */
    public static volatile java.util.function.BiConsumer<ServerLevel, net.minecraft.world.level.ChunkPos> chunkChanged = (level, pos) -> {};

    public static boolean paint(ServerLevel level, BlockPos pos, int color) {
        return paint(level, pos, color, false);
    }

    /** @param glow glow paint (full brightness in the dark) */
    public static boolean paint(ServerLevel level, BlockPos pos, int color, boolean glow) {
        if (!level.isLoaded(pos)) return false; // never load chunks just to paint
        BlockState state = level.getBlockState(pos);
        // Air and invisible blocks have nothing to paint. Signs and decorated pots are "invisible"
        // as blocks but are drawn by their block entity, which we can paint.
        if (state.isAir() || (state.getRenderShape() == RenderShape.INVISIBLE && !state.hasBlockEntity())) return false;

        boolean changed = paintOne(level, pos, state, color, glow);
        for (BlockPos part : MultiBlockParts.otherParts(level, pos, state)) {
            changed |= paintOne(level, part, level.getBlockState(part), color, glow);
        }
        return changed;
    }

    private static boolean paintOne(ServerLevel level, BlockPos pos, BlockState state, int color, boolean glow) {
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkPaintData data = Services.PLATFORM.getPaintData(chunk);
        PaintEntry old = data.get(pos);
        PaintEntry entry = new PaintEntry(color & 0xFFFFFF, glow, state.getBlock());
        if (entry.equals(old)) return false;

        data.put(pos, entry);
        chunk.setUnsaved(true);
        chunkChanged.accept(level, chunk.getPos());
        Services.PLATFORM.sendToPlayersTrackingChunk(level, chunk.getPos(),
                new PaintChangePayload(pos.immutable(), true, entry.color(), entry.glow(), entry.block()));
        return true;
    }

    /**
     * Scrubs a block, plus the other half of two-part blocks.
     * @return true if there was paint to remove
     */
    public static boolean clear(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        boolean changed = clearOne(level, pos);
        for (BlockPos part : MultiBlockParts.otherParts(level, pos, level.getBlockState(pos))) {
            changed |= clearOne(level, part);
        }
        return changed;
    }

    private static boolean clearOne(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkPaintData data = Services.PLATFORM.findPaintData(chunk);
        if (data == null || !data.remove(pos)) return false;

        if (data.isEmpty()) Services.PLATFORM.removePaintData(chunk); // nothing left: the chunk saves no paint record
        chunk.setUnsaved(true);
        chunkChanged.accept(level, chunk.getPos());
        Services.PLATFORM.sendToPlayersTrackingChunk(level, chunk.getPos(),
                new PaintChangePayload(pos.immutable(), false, 0, false, Blocks.AIR));
        return true;
    }

    /** Called when a block changes. Paint on a block that was replaced is removed for good. */
    public static void onBlockChanged(ServerLevel level, BlockPos pos, BlockState newState) {
        if (!level.isLoaded(pos)) return;
        ChunkPaintData data = Services.PLATFORM.findPaintData(level.getChunkAt(pos));
        PaintEntry entry = data == null ? null : data.get(pos);
        if (entry == null || entry.block() == newState.getBlock()) return;
        if (!PaintFamilies.keepsPaint(entry.block(), newState)) {
            PaintCarry.onPaintRemoved(level, pos, newState, entry); // a falling block may pick it up
            PistonPaint.onPaintRemoved(level, pos, entry);          // or a piston may be moving it
            clearOne(level, pos); // only this spot: the other half reports its own change
            return;
        }
        // Same object, new block (cauldron filled, flower potted...): keep the paint, follow the block.
        LevelChunk chunk = level.getChunkAt(pos);
        PaintEntry moved = new PaintEntry(entry.color(), entry.glow(), newState.getBlock());
        data.put(pos, moved);
        chunk.setUnsaved(true);
        chunkChanged.accept(level, chunk.getPos());
        Services.PLATFORM.sendToPlayersTrackingChunk(level, chunk.getPos(),
                new PaintChangePayload(pos.immutable(), true, moved.color(), moved.glow(), moved.block()));
    }

    /** True if this block currently has (non-stale) paint. */
    public static boolean isPainted(ServerLevel level, BlockPos pos) {
        return get(level, pos) != null;
    }

    /** The paint on this block, or null (also null if it belongs to a block that has since been replaced). */
    @org.jetbrains.annotations.Nullable
    public static PaintEntry get(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        ChunkPaintData data = Services.PLATFORM.findPaintData(level.getChunkAt(pos));
        PaintEntry entry = data == null ? null : data.get(pos);
        return entry != null && PaintFamilies.keepsPaint(entry.block(), level.getBlockState(pos)) ? entry : null;
    }

    /** Called when a player is sent a chunk. Chunks without paint send nothing. */
    public static void onChunkSent(ServerPlayer player, LevelChunk chunk) {
        ChunkPaintData data = Services.PLATFORM.findPaintData(chunk);
        if (data != null && !data.isEmpty()) {
            Services.PLATFORM.sendToPlayer(player, ChunkPaintPayload.of(chunk.getPos(), data));
        }
    }
}
