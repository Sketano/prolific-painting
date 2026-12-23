package com.sketano.prolificpainting.painting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sketano.prolificpainting.ProlificPainting;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * A fixed, compact copy of paint in one chunk (all of it, or just some changes), used for packets and
 * for saving. Each different paint is listed once and every painted block points to it by number, so
 * a big wall in one color costs a couple of bytes per block.
 *
 * <p>Never changes after it's made. That matters for packets: Minecraft writes them on the network
 * thread, while the server thread may already be painting the same chunk again.
 */
public final class PalettedPaint {
    /** Number used for "no paint here any more". Paint n of the palette is written as n + 1. */
    private static final int REMOVED = 0;
    private static final Direction[] FACES = Direction.values();

    @FunctionalInterface
    public interface Visitor {
        /**
         * @param packed position in the chunk (see {@link ChunkPaintData#pack})
         * @param paint  null if the paint there was removed
         */
        void visit(int packed, @Nullable PaintEntry paint);
    }

    private final List<PaintEntry> palette;
    /** Packed positions, ascending. */
    private final int[] positions;
    /** For each position: 0 = removed, otherwise palette number + 1. */
    private final int[] paints;

    private PalettedPaint(List<PaintEntry> palette, int[] positions, int[] paints) {
        this.palette = palette;
        this.positions = positions;
        this.paints = paints;
    }

    /** @param entries packed position → paint; a null value means the paint there was removed */
    public static PalettedPaint of(Int2ObjectMap<PaintEntry> entries) {
        int[] positions = entries.keySet().toIntArray();
        Arrays.sort(positions); // neighbors end up next to each other, which packs and compresses best
        int[] paints = new int[positions.length];
        List<PaintEntry> palette = new ArrayList<>();
        Object2IntOpenHashMap<PaintEntry> numbers = new Object2IntOpenHashMap<>();
        for (int i = 0; i < positions.length; i++) {
            PaintEntry entry = entries.get(positions[i]);
            if (entry == null) continue; // stays REMOVED
            int number = numbers.getInt(entry); // 0 if not listed yet
            if (number == 0) {
                palette.add(entry);
                number = palette.size();
                numbers.put(entry, number);
            }
            paints[i] = number;
        }
        return new PalettedPaint(List.copyOf(palette), positions, paints);
    }

    public int size() {
        return positions.length;
    }

    /** How many different paints there are. */
    public int paletteSize() {
        return palette.size();
    }

    public void forEach(Visitor visitor) {
        for (int i = 0; i < positions.length; i++) {
            visitor.visit(positions[i], paints[i] == REMOVED ? null : palette.get(paints[i] - 1));
        }
    }

    // --- Packets ---

    private static final StreamCodec<RegistryFriendlyByteBuf, Block> BLOCK = ByteBufCodecs.registry(Registries.BLOCK);

    public static final StreamCodec<RegistryFriendlyByteBuf, PalettedPaint> STREAM_CODEC =
            StreamCodec.of((buf, paint) -> paint.write(buf), PalettedPaint::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(palette.size());
        for (PaintEntry entry : palette) {
            BLOCK.encode(buf, entry.block());
            int painted = 0; // one bit per painted face; 0 = the whole block has one paint
            for (Direction face : FACES) if (entry.faces() != null && entry.covers(face)) painted |= 1 << face.ordinal();
            buf.writeByte(painted);
            if (painted == 0) {
                writePaint(buf, entry.color(), entry.glow());
            } else {
                for (Direction face : FACES) if (entry.covers(face)) writePaint(buf, entry.color(face), entry.glow(face));
            }
        }
        buf.writeVarInt(positions.length);
        int previous = 0;
        for (int i = 0; i < positions.length; i++) {
            buf.writeVarInt(positions[i] - previous); // the step from the last position: usually 1 or 2 bytes
            buf.writeVarInt(paints[i]);
            previous = positions[i];
        }
    }

    private static void writePaint(RegistryFriendlyByteBuf buf, int color, boolean glow) {
        buf.writeMedium(color); // 3 bytes is exactly RGB
        buf.writeBoolean(glow);
    }

    private static FacePaints.Face readPaint(RegistryFriendlyByteBuf buf) {
        int color = buf.readUnsignedMedium();
        return new FacePaints.Face(color, buf.readBoolean());
    }

    private static PalettedPaint read(RegistryFriendlyByteBuf buf) {
        int paletteSize = buf.readVarInt();
        List<PaintEntry> palette = new ArrayList<>();
        for (int i = 0; i < paletteSize; i++) {
            Block block = BLOCK.decode(buf);
            int painted = buf.readByte();
            if (painted == 0) {
                FacePaints.Face paint = readPaint(buf);
                palette.add(new PaintEntry(paint.color(), paint.glow(), block));
            } else {
                FacePaints faces = FacePaints.NONE;
                for (Direction face : FACES) if ((painted & 1 << face.ordinal()) != 0) faces = faces.with(face, readPaint(buf));
                palette.add(new PaintEntry(0, false, block, faces));
            }
        }
        int count = buf.readVarInt();
        int[] positions = new int[count];
        int[] paints = new int[count];
        int previous = 0;
        for (int i = 0; i < count; i++) {
            previous += buf.readVarInt();
            positions[i] = previous;
            paints[i] = buf.readVarInt();
        }
        return new PalettedPaint(List.copyOf(palette), positions, paints);
    }

    // --- Saving (used by ChunkPaintData, which owns the format's version) ---

    private record SavedFace(Direction face, int color, boolean glow) {
        static final Codec<SavedFace> CODEC = RecordCodecBuilder.create(i -> i.group(
                Direction.CODEC.fieldOf("face").forGetter(SavedFace::face),
                Codec.INT.fieldOf("color").forGetter(SavedFace::color),
                Codec.BOOL.optionalFieldOf("glow", false).forGetter(SavedFace::glow)
        ).apply(i, SavedFace::new));
    }

    /**
     * A block's ID rather than the block, so paint on a block whose mod was removed can still be read (and dropped).
     *
     * @param faces the painted faces, or empty if the whole block has one paint
     */
    private record SavedPaint(int color, boolean glow, ResourceLocation block, List<SavedFace> faces) {
        static final Codec<SavedPaint> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("color").forGetter(SavedPaint::color),
                Codec.BOOL.optionalFieldOf("glow", false).forGetter(SavedPaint::glow),
                ResourceLocation.CODEC.fieldOf("block").forGetter(SavedPaint::block),
                SavedFace.CODEC.listOf().optionalFieldOf("faces", List.of()).forGetter(SavedPaint::faces)
        ).apply(i, SavedPaint::new));

        static SavedPaint of(PaintEntry entry) {
            List<SavedFace> faces = new ArrayList<>();
            if (entry.faces() != null) {
                for (Direction face : FACES) {
                    if (entry.covers(face)) faces.add(new SavedFace(face, entry.color(face), entry.glow(face)));
                }
            }
            return new SavedPaint(entry.color(), entry.glow(), BuiltInRegistries.BLOCK.getKey(entry.block()), faces);
        }

        /** Null if the block no longer exists. */
        @Nullable
        PaintEntry toEntry() {
            Block found = BuiltInRegistries.BLOCK.getOptional(block).orElse(null);
            if (found == null) return null;
            if (faces.isEmpty()) return new PaintEntry(color & 0xFFFFFF, glow, found);
            FacePaints paints = FacePaints.NONE;
            for (SavedFace face : faces) paints = paints.with(face.face(), new FacePaints.Face(face.color(), face.glow()));
            return new PaintEntry(color, glow, found, paints);
        }
    }

    /** The compact saved form: a list of paints, and two equally long number lists. */
    record Saved(int version, List<SavedPaint> palette, int[] positions, int[] paints) {
        private static final Codec<int[]> INTS = Codec.INT_STREAM.xmap(IntStream::toArray, IntStream::of);

        static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("version").forGetter(Saved::version),
                SavedPaint.CODEC.listOf().fieldOf("palette").forGetter(Saved::palette),
                INTS.fieldOf("positions").forGetter(Saved::positions),
                INTS.fieldOf("paints").forGetter(Saved::paints)
        ).apply(i, Saved::new));

        /** Hands over every block's paint. Skips (and reports) what can't be used instead of losing the whole chunk. */
        void forEach(Visitor visitor) {
            List<PaintEntry> resolved = new ArrayList<>(palette.size());
            for (SavedPaint paint : palette) resolved.add(paint.toEntry());
            int removedBlocks = 0;
            int damaged = Math.abs(positions.length - paints.length);
            for (int i = 0; i < Math.min(positions.length, paints.length); i++) {
                int number = paints[i] - 1;
                if (number < 0 || number >= resolved.size()) {
                    damaged++;
                } else if (resolved.get(number) == null) {
                    removedBlocks++;
                } else {
                    visitor.visit(positions[i], resolved.get(number));
                }
            }
            if (removedBlocks > 0) {
                ProlificPainting.LOGGER.warn("Dropped paint on {} block(s) whose block no longer exists.", removedBlocks);
            }
            if (damaged > 0) {
                ProlificPainting.LOGGER.warn("Skipped {} unreadable paint record(s) in a chunk. Its other paint was loaded.", damaged);
            }
        }
    }

    Saved toSaved(int version) {
        return new Saved(version, palette.stream().map(SavedPaint::of).toList(), positions, paints);
    }
}
