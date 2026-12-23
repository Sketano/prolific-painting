package com.sketano.prolificpainting.painting;

import com.sketano.prolificpainting.network.ChunkPaintPayload;
import com.sketano.prolificpainting.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
        if (!canBePainted(state)) return false;

        try (PaintSync.Group ignored = PaintSync.group(level)) { // both halves of a door in one update
            boolean changed = paintOne(level, pos, state, color, glow);
            for (BlockPos part : MultiBlockParts.otherParts(level, pos, state)) {
                changed |= paintOne(level, part, level.getBlockState(part), color, glow);
            }
            return changed;
        }
    }

    /**
     * Paints one face and leaves the rest of the block as it is, also if it was painted whole.
     * Blocks without separate faces (see {@link FacePaintRules}) are painted whole.
     * @return true if any paint actually changed
     */
    public static boolean paintFace(ServerLevel level, BlockPos pos, Direction face, int color, boolean glow) {
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (!FacePaintRules.allowsFaces(state)) return paint(level, pos, color, glow);
        if (!canBePainted(state)) return false;

        FacePaints.Face paint = new FacePaints.Face(color, glow);
        PaintEntry old = get(level, pos); // null if the paint there belonged to a block that's gone
        PaintEntry entry = old == null
                ? PaintEntry.ofFaces(FacePaints.NONE.with(face, paint), state.getBlock())
                : old.withFace(face, paint).withBlock(state.getBlock());
        return store(level, pos, entry);
    }

    /**
     * Puts paint that came along with a block (moved, fallen, placed from an item...) on the block
     * that is now at this spot. Faces must already be turned the way the block was.
     * @return true if any paint actually changed
     */
    public static boolean place(ServerLevel level, BlockPos pos, PaintEntry paint) {
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        PaintEntry fitted = fit(paint, state);
        if (fitted.faces() == null) return paint(level, pos, fitted.color(), fitted.glow()); // both halves of a door
        return canBePainted(state) && store(level, pos, fitted);
    }

    /** The paint as this block can have it: blocks without separate faces get the one that stands for the whole block. */
    public static PaintEntry fit(PaintEntry paint, BlockState state) {
        return paint.faces() == null || FacePaintRules.allowsFaces(state)
                ? paint.withBlock(state.getBlock())
                : new PaintEntry(paint.color(), paint.glow(), state.getBlock());
    }

    /** Air and invisible blocks have nothing to paint. */
    private static boolean canBePainted(BlockState state) {
        // Signs and decorated pots are "invisible" as blocks but are drawn by their block entity, which we can paint.
        return !state.isAir() && (state.getRenderShape() != RenderShape.INVISIBLE || state.hasBlockEntity());
    }

    private static boolean paintOne(ServerLevel level, BlockPos pos, BlockState state, int color, boolean glow) {
        return store(level, pos, new PaintEntry(color & 0xFFFFFF, glow, state.getBlock()));
    }

    /** Saves a block's new paint and tells everyone who needs to know. @return false if it already had exactly this paint */
    private static boolean store(ServerLevel level, BlockPos pos, PaintEntry entry) {
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkPaintData data = Services.PLATFORM.getPaintData(chunk);
        if (entry.equals(data.get(pos))) return false;

        data.put(pos, entry);
        chunk.setUnsaved(true);
        chunkChanged.accept(level, chunk.getPos());
        PaintSync.changed(level, pos, entry);
        return true;
    }

    /**
     * Scrubs a block, plus the other half of two-part blocks.
     * @return true if there was paint to remove
     */
    public static boolean clear(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        try (PaintSync.Group ignored = PaintSync.group(level)) {
            boolean changed = clearOne(level, pos);
            for (BlockPos part : MultiBlockParts.otherParts(level, pos, level.getBlockState(pos))) {
                changed |= clearOne(level, part);
            }
            return changed;
        }
    }

    /**
     * Scrubs one face if the block was painted by face, or all of it if it was painted whole.
     * @return true if there was paint to remove
     */
    public static boolean clearFace(ServerLevel level, BlockPos pos, Direction face) {
        PaintEntry old = get(level, pos);
        if (old == null || old.faces() == null) return clear(level, pos);
        if (!old.covers(face)) return false;
        PaintEntry left = old.withFace(face, null);
        return left == null ? clearOne(level, pos) : store(level, pos, left);
    }

    private static boolean clearOne(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkPaintData data = Services.PLATFORM.findPaintData(chunk);
        if (data == null || !data.remove(pos)) return false;

        if (data.isEmpty()) Services.PLATFORM.removePaintData(chunk); // nothing left: the chunk saves no paint record
        chunk.setUnsaved(true);
        chunkChanged.accept(level, chunk.getPos());
        PaintSync.changed(level, pos, null);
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
        store(level, pos, entry.withBlock(newState.getBlock()));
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
