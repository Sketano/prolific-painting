package com.sketano.prolificpainting.painting;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import org.jetbrains.annotations.Nullable;

/**
 * One chunk's paint, split into 16×16×16 sections. Never changes: {@link #with} makes a new snapshot
 * that copies only the sections it touches and shares the rest. So a stroke on a heavily painted
 * chunk costs one section's copy, not the whole chunk's, and other threads can read without locks.
 */
public final class PaintSnapshot implements IntFunction<PaintEntry> {
    /** Packed positions are y, then 4 bits z, 4 bits x: the lowest 12 bits are the place in the section. */
    private static final int SECTION_BITS = 12;
    private static final int IN_SECTION = (1 << SECTION_BITS) - 1;

    private static final PaintSnapshot EMPTY = new PaintSnapshot(0, newSections(0));

    private final int minSection;
    /** Section maps from minSection upwards; null = no paint in that section. */
    private final Int2ObjectOpenHashMap<PaintEntry>[] sections;

    private PaintSnapshot(int minSection, Int2ObjectOpenHashMap<PaintEntry>[] sections) {
        this.minSection = minSection;
        this.sections = sections;
    }

    /** Null if there is no paint. */
    @Nullable
    public static PaintSnapshot of(PalettedPaint paint) {
        return EMPTY.with(paint);
    }

    /** Paint at a packed position (see {@link ChunkPaintData#pack}), or null. Runs for every meshed block: no allocation. */
    @Nullable
    public PaintEntry get(int packed) {
        Int2ObjectOpenHashMap<PaintEntry> section = section(packed >> SECTION_BITS);
        return section == null ? null : section.get(packed & IN_SECTION);
    }

    @Override
    @Nullable
    public PaintEntry apply(int packed) {
        return get(packed);
    }

    /** This paint with some changes made, or null if no paint is left. */
    @Nullable
    public PaintSnapshot with(PalettedPaint changes) {
        Int2ObjectOpenHashMap<Int2ObjectOpenHashMap<PaintEntry>> touched = new Int2ObjectOpenHashMap<>();
        changes.forEach((packed, entry) -> {
            int sectionY = packed >> SECTION_BITS;
            Int2ObjectOpenHashMap<PaintEntry> section = touched.get(sectionY);
            if (section == null) {
                Int2ObjectOpenHashMap<PaintEntry> old = section(sectionY);
                section = old == null ? new Int2ObjectOpenHashMap<>() : new Int2ObjectOpenHashMap<>(old);
                touched.put(sectionY, section);
            }
            if (entry == null) section.remove(packed & IN_SECTION); else section.put(packed & IN_SECTION, entry);
        });

        // The range of sections that still have paint.
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int i = 0; i < sections.length; i++) {
            int y = minSection + i;
            if (sections[i] == null || touched.containsKey(y)) continue;
            min = Math.min(min, y);
            max = Math.max(max, y);
        }
        for (int y : touched.keySet()) {
            if (touched.get(y).isEmpty()) continue;
            min = Math.min(min, y);
            max = Math.max(max, y);
        }
        if (min > max) return null;

        Int2ObjectOpenHashMap<PaintEntry>[] next = newSections(max - min + 1);
        for (int i = 0; i < next.length; i++) {
            Int2ObjectOpenHashMap<PaintEntry> section = touched.containsKey(min + i) ? touched.get(min + i) : section(min + i);
            next[i] = section == null || section.isEmpty() ? null : section;
        }
        return new PaintSnapshot(min, next);
    }

    /** Calls back with the Y of each section that has paint. */
    public void forEachSection(IntConsumer sectionY) {
        for (int i = 0; i < sections.length; i++) {
            if (sections[i] != null) sectionY.accept(minSection + i);
        }
    }

    /** True if both hold the very same (not copied) data for a section. For tests. */
    public boolean sharesSection(PaintSnapshot other, int sectionY) {
        return section(sectionY) == other.section(sectionY);
    }

    @Nullable
    private Int2ObjectOpenHashMap<PaintEntry> section(int sectionY) {
        int index = sectionY - minSection;
        return index < 0 || index >= sections.length ? null : sections[index];
    }

    @SuppressWarnings("unchecked")
    private static Int2ObjectOpenHashMap<PaintEntry>[] newSections(int size) {
        return new Int2ObjectOpenHashMap[size];
    }
}
