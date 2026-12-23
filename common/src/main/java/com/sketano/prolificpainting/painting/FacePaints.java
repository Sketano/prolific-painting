package com.sketano.prolificpainting.painting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/** Paint on the separate faces of one block: each face has its own paint or none. Never changes after it's made. */
public final class FacePaints {
    /** Paint on one face. (Pixel painting would later give a face a grid here instead of one color.) */
    public record Face(int color, boolean glow) {
        public Face {
            color &= 0xFFFFFF;
        }
    }

    /** Cached: {@code Direction.values()} copies its array on every call. */
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    public static final FacePaints NONE = new FacePaints(new Face[DIRECTIONS.length]);

    private record SavedFace(Direction face, int color, boolean glow) {
        static final Codec<SavedFace> CODEC = RecordCodecBuilder.create(i -> i.group(
                Direction.CODEC.fieldOf("face").forGetter(SavedFace::face),
                Codec.INT.fieldOf("color").forGetter(SavedFace::color),
                Codec.BOOL.optionalFieldOf("glow", false).forGetter(SavedFace::glow)
        ).apply(i, SavedFace::new));
    }

    /**
     * A list of the painted faces. The same in every saved format (chunks, items, falling blocks,
     * structures, contraptions), so a change here means a new version of all of them.
     */
    public static final Codec<FacePaints> CODEC = SavedFace.CODEC.listOf().xmap(FacePaints::fromSaved, FacePaints::toSaved);

    /** By {@link Direction#ordinal}; null = bare. */
    private final Face[] faces;
    /** Kept, because paints are looked up in a palette whenever a chunk is saved or sent. */
    private final int hash;

    private FacePaints(Face[] faces) {
        this.faces = faces;
        this.hash = Arrays.hashCode(faces);
    }

    /** The same paint on every face. */
    public static FacePaints all(Face paint) {
        Face[] faces = new Face[DIRECTIONS.length];
        Arrays.fill(faces, paint);
        return new FacePaints(faces);
    }

    /** The paint on a face, or null if it's bare. */
    @Nullable
    public Face get(Direction face) {
        return faces[face.ordinal()];
    }

    /** A copy with one face painted, or bare if {@code paint} is null. */
    public FacePaints with(Direction face, @Nullable Face paint) {
        Face[] copy = faces.clone();
        copy[face.ordinal()] = paint;
        return new FacePaints(copy);
    }

    /** A copy whose paint moved to other faces, for a block that was turned or mirrored. @param to where each face ends up */
    public FacePaints turned(UnaryOperator<Direction> to) {
        Face[] moved = new Face[DIRECTIONS.length];
        for (Direction from : DIRECTIONS) moved[to.apply(from).ordinal()] = get(from);
        return new FacePaints(moved);
    }

    /** For saving: {@link #NONE} stands for "the whole block has one paint". */
    static FacePaints orNone(@Nullable FacePaints faces) {
        return faces == null ? NONE : faces;
    }

    private static FacePaints fromSaved(List<SavedFace> saved) {
        FacePaints faces = NONE;
        for (SavedFace face : saved) faces = faces.with(face.face(), new Face(face.color(), face.glow()));
        return faces;
    }

    private List<SavedFace> toSaved() {
        List<SavedFace> saved = new ArrayList<>();
        for (Direction direction : DIRECTIONS) {
            Face face = get(direction);
            if (face != null) saved.add(new SavedFace(direction, face.color(), face.glow()));
        }
        return saved;
    }

    public boolean isEmpty() {
        for (Face face : faces) if (face != null) return false;
        return true;
    }

    /** True if all six faces have the same paint, so the block is simply painted whole. */
    public boolean isWholeBlock() {
        for (Face face : faces) if (face == null || !face.equals(faces[0])) return false;
        return true;
    }

    /**
     * The one paint that stands for the block where only one fits (distant terrain, for example): the
     * top face, or else the most common paint on the sides, or else the bottom. Null if all are bare.
     */
    @Nullable
    public Face main() {
        Face top = get(Direction.UP);
        if (top != null) return top;
        Face best = null;
        int bestCount = 0;
        for (Direction side : SIDES) {
            Face paint = get(side);
            if (paint == null) continue;
            int count = 0;
            for (Direction other : SIDES) if (paint.equals(get(other))) count++;
            if (count > bestCount) { // on a tie the first side wins, so the answer is always the same
                best = paint;
                bestCount = count;
            }
        }
        return best != null ? best : get(Direction.DOWN);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof FacePaints that && hash == that.hash && Arrays.equals(faces, that.faces));
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder("faces[");
        for (Direction direction : DIRECTIONS) {
            Face face = get(direction);
            if (face == null) continue;
            if (text.length() > 6) text.append(", ");
            text.append(direction.getSerializedName()).append('=').append(String.format("#%06X", face.color())).append(face.glow() ? " glow" : "");
        }
        return text.append(']').toString();
    }
}
