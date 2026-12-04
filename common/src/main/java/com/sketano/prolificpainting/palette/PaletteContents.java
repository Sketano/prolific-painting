package com.sketano.prolificpainting.palette;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sketano.prolificpainting.tools.PaintLoad;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * What's on a palette: up to {@link #SLOTS} paints and which one is selected. Immutable: every
 * change returns a new value (data components must not be changed in place).
 */
public record PaletteContents(List<Optional<PaintLoad>> slots, int selected) {
    public static final int SLOTS = 6;
    public static final PaletteContents EMPTY = new PaletteContents(Collections.nCopies(SLOTS, Optional.empty()), 0);

    private record SavedSlot(int slot, PaintLoad paint) {
        static final Codec<SavedSlot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(SavedSlot::slot),
                PaintLoad.CODEC.fieldOf("paint").forGetter(SavedSlot::paint)
        ).apply(i, SavedSlot::new));
    }

    /** Saved as a list of filled slots only, so empty palettes stay tiny. */
    public static final Codec<PaletteContents> CODEC = RecordCodecBuilder.create(i -> i.group(
            SavedSlot.CODEC.listOf().fieldOf("slots").forGetter(PaletteContents::filledSlots),
            Codec.INT.optionalFieldOf("selected", 0).forGetter(PaletteContents::selected)
    ).apply(i, PaletteContents::fromSaved));

    public static final StreamCodec<ByteBuf, PaletteContents> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(PaintLoad.STREAM_CODEC).apply(ByteBufCodecs.list(SLOTS)), PaletteContents::slots,
            ByteBufCodecs.VAR_INT, PaletteContents::selected,
            PaletteContents::new);

    public PaletteContents {
        // Always exactly SLOTS slots and a valid selection, whatever was loaded.
        List<Optional<PaintLoad>> fixed = new ArrayList<>(slots.subList(0, Math.min(SLOTS, slots.size())));
        while (fixed.size() < SLOTS) fixed.add(Optional.empty());
        slots = List.copyOf(fixed);
        selected = Mth.clamp(selected, 0, SLOTS - 1);
    }

    private static PaletteContents fromSaved(List<SavedSlot> saved, int selected) {
        List<Optional<PaintLoad>> slots = new ArrayList<>(Collections.nCopies(SLOTS, Optional.empty()));
        for (SavedSlot s : saved) {
            if (s.slot() >= 0 && s.slot() < SLOTS) slots.set(s.slot(), Optional.of(s.paint()));
        }
        return new PaletteContents(slots, selected);
    }

    private List<SavedSlot> filledSlots() {
        List<SavedSlot> out = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            int slot = i;
            slots.get(i).ifPresent(p -> out.add(new SavedSlot(slot, p)));
        }
        return out;
    }

    @Nullable
    public PaintLoad selectedPaint() {
        return slots.get(selected).orElse(null);
    }

    public boolean isEmpty() {
        return slots.stream().noneMatch(Optional::isPresent);
    }

    public PaletteContents withSlot(int slot, @Nullable PaintLoad paint) {
        List<Optional<PaintLoad>> next = new ArrayList<>(slots);
        next.set(slot, Optional.ofNullable(paint == null || paint.amount() <= 0 ? null : paint));
        return new PaletteContents(next, selected);
    }

    /** Next filled slot after the selected one (wrapping), or the same if none is filled. */
    public PaletteContents selectNext() {
        for (int step = 1; step <= SLOTS; step++) {
            int slot = (selected + step) % SLOTS;
            if (slots.get(slot).isPresent()) return new PaletteContents(slots, slot);
        }
        return this;
    }

    /**
     * Where new paint from a dip goes: the slot that already holds this paint (top it up), else the
     * first empty slot, else the selected slot (replaced).
     */
    public int slotFor(PaintLoad incoming) {
        for (int i = 0; i < SLOTS; i++) {
            if (incoming.samePaint(slots.get(i).orElse(null))) return i;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (slots.get(i).isEmpty()) return i;
        }
        return selected;
    }
}
