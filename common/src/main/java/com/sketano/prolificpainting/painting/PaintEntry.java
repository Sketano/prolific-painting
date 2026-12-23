package com.sketano.prolificpainting.painting;

import java.util.function.UnaryOperator;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Paint on one block: the whole block in one paint, or separate faces.
 *
 * @param color 0xRRGGBB. With separate faces, the paint that stands for the whole block (see
 *              {@link FacePaints#main}); it's worked out here, whatever was passed in.
 * @param glow  glow paint: drawn at full brightness in the dark (gives off no light). Same rule.
 * @param block the block that was painted. If a different block is at that spot now, the paint is stale
 *              and ignored. This catches every way a block can change without hooking each one.
 * @param faces paint per face, or null if the whole block has one paint. Six equal faces become
 *              whole-block paint, so the same look is always stored the same way.
 */
public record PaintEntry(int color, boolean glow, Block block, @Nullable FacePaints faces) {
    public PaintEntry {
        if (faces != null) {
            FacePaints.Face main = faces.main();
            if (main == null) throw new IllegalArgumentException("Paint with no painted face");
            color = main.color();
            glow = main.glow();
            if (faces.isWholeBlock()) faces = null;
        }
    }

    /** The whole block in one paint. */
    public PaintEntry(int color, boolean glow, Block block) {
        this(color, glow, block, null);
    }

    /** Separate faces, or null if none is painted. */
    @Nullable
    public static PaintEntry ofFaces(FacePaints faces, Block block) {
        return faces.isEmpty() ? null : new PaintEntry(0, false, block, faces);
    }

    // The next three run while chunks are built, so they don't create objects.

    /** True if this face has paint. */
    public boolean covers(Direction face) {
        return faces == null || faces.get(face) != null;
    }

    /** The color of a face. Only for faces that have paint (see {@link #covers}). */
    public int color(Direction face) {
        return faces == null ? color : faces.get(face).color();
    }

    /** Whether a face has glow paint. Only for faces that have paint (see {@link #covers}). */
    public boolean glow(Direction face) {
        return faces == null ? glow : faces.get(face).glow();
    }

    /** This paint with one face changed (null = made bare), or null if no paint is left. */
    @Nullable
    public PaintEntry withFace(Direction face, @Nullable FacePaints.Face paint) {
        FacePaints now = faces != null ? faces : FacePaints.all(new FacePaints.Face(color, glow));
        return ofFaces(now.with(face, paint), block);
    }

    /** The same paint on another block (a pot that got a flower, copper that oxidized...). */
    public PaintEntry withBlock(Block other) {
        return new PaintEntry(color, glow, other, faces);
    }

    /** The same paint after its block was turned or mirrored. @param to where each face ends up */
    public PaintEntry turned(UnaryOperator<Direction> to) {
        return faces == null ? this : new PaintEntry(color, glow, block, faces.turned(to));
    }

    /** The paint without its block. */
    public Coat coat() {
        return new Coat(color, glow, faces);
    }
}
