package com.sketano.prolificpainting.painting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Paint without its block: what a painted block item or a falling block carries. Put it back on a
 * block with {@link #on}. The parts mean the same as in {@link PaintEntry}.
 */
public record Coat(int color, boolean glow, @Nullable FacePaints faces) {
    /**
     * Bump when the saved form changes, and keep reading the old one.
     * 1: color, optional "glow"; never wrote a number. 2: + optional "faces" (missing = whole block, so
     * version 1 loads unchanged). Older mod versions read version 2 as one color.
     */
    public static final int DATA_VERSION = 2;

    /** Saved on items and falling blocks. */
    public static final Codec<Coat> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("color").forGetter(Coat::color),
            Codec.BOOL.optionalFieldOf("glow", false).forGetter(Coat::glow),
            FacePaints.CODEC.optionalFieldOf("faces", FacePaints.NONE).forGetter(coat -> FacePaints.orNone(coat.faces)),
            Codec.INT.optionalFieldOf("version", 1).forGetter(coat -> DATA_VERSION)
    ).apply(i, (color, glow, faces, version) -> new Coat(color, glow, faces.isEmpty() ? null : faces)));

    /** Whole-block paint is written exactly as packet version 1 did (color, glow), so older clients can still read those items. */
    public static final StreamCodec<ByteBuf, Coat> STREAM_CODEC = StreamCodec.of(Coat::write, Coat::read);

    /** Cached: {@code Direction.values()} copies its array on every call. */
    private static final Direction[] DIRECTIONS = Direction.values();

    public Coat {
        if (faces != null) {
            FacePaints.Face main = faces.main();
            if (main == null) throw new IllegalArgumentException("Paint with no painted face");
            color = main.color();
            glow = main.glow();
            if (faces.isWholeBlock()) faces = null;
        }
        color &= 0xFFFFFF;
    }

    public PaintEntry on(Block block) {
        return new PaintEntry(color, glow, block, faces);
    }

    private static void write(ByteBuf buf, Coat coat) {
        int painted = 0; // one bit per painted face; 0 = the whole block has one paint
        for (Direction face : DIRECTIONS) if (coat.faces != null && coat.faces.get(face) != null) painted |= 1 << face.ordinal();
        buf.writeByte(painted);
        if (painted == 0) {
            writeFace(buf, coat.color, coat.glow);
            return;
        }
        for (Direction face : DIRECTIONS) {
            FacePaints.Face paint = coat.faces.get(face);
            if (paint != null) writeFace(buf, paint.color(), paint.glow());
        }
    }

    private static Coat read(ByteBuf buf) {
        int painted = buf.readByte();
        if (painted == 0) {
            FacePaints.Face paint = readFace(buf);
            return new Coat(paint.color(), paint.glow(), null);
        }
        FacePaints faces = FacePaints.NONE;
        for (Direction face : DIRECTIONS) if ((painted & 1 << face.ordinal()) != 0) faces = faces.with(face, readFace(buf));
        return new Coat(0, false, faces);
    }

    private static void writeFace(ByteBuf buf, int color, boolean glow) {
        buf.writeMedium(color); // 3 bytes is exactly RGB
        buf.writeBoolean(glow);
    }

    private static FacePaints.Face readFace(ByteBuf buf) {
        int color = buf.readUnsignedMedium();
        return new FacePaints.Face(color, buf.readBoolean());
    }
}
