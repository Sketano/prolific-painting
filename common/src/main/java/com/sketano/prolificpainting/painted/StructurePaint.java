package com.sketano.prolificpainting.painted;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.FacePaints;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.platform.Services;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Paint in structure templates (structure blocks, {@code /place}, datapack/worldgen structures).
 * Stored as an extra list in the template's file, which vanilla ignores, so painted structures
 * still load without the mod (just unpainted). Hooked in by a small Mixin on {@link StructureTemplate}.
 */
public final class StructurePaint {
    private static final String KEY = "prolificpainting:paint", VERSION_KEY = "prolificpainting:paint_version";
    /** 1: one color per block. 2: + optional "faces" (missing = whole block, so version 1 loads unchanged). */
    private static final int VERSION = 2;

    /** One painted block, relative to the template's corner (like the template's own block list). */
    public record Entry(BlockPos pos, PaintEntry paint) {}

    private StructurePaint() {}

    /** Saving a template from the world: note the paint in the area. Reads only painted chunks' paint lists. */
    public static List<Entry> capture(Level level, BlockPos corner, Vec3i size) {
        if (!PaintSettings.structurePaint || !(level instanceof ServerLevel server)) return List.of();
        BlockPos far = corner.offset(size).offset(-1, -1, -1);
        BlockPos min = new BlockPos(Math.min(corner.getX(), far.getX()), Math.min(corner.getY(), far.getY()), Math.min(corner.getZ(), far.getZ()));
        BlockPos max = new BlockPos(Math.max(corner.getX(), far.getX()), Math.max(corner.getY(), far.getY()), Math.max(corner.getZ(), far.getZ()));
        List<Entry> out = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                LevelChunk chunk = server.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null || !Services.PLATFORM.hasPaintData(chunk)) continue;
                for (Int2ObjectMap.Entry<PaintEntry> e : Services.PLATFORM.getPaintData(chunk).view().int2ObjectEntrySet()) {
                    int key = e.getIntKey();
                    pos.set((cx << 4) | (key & 15), key >> 8, (cz << 4) | ((key >> 4) & 15));
                    if (pos.getX() < min.getX() || pos.getY() < min.getY() || pos.getZ() < min.getZ()
                            || pos.getX() > max.getX() || pos.getY() > max.getY() || pos.getZ() > max.getZ()) continue;
                    PaintEntry paint = PaintManager.get(server, pos); // skips paint left on replaced blocks
                    if (paint != null) out.add(new Entry(pos.subtract(min), paint));
                }
            }
        }
        return out;
    }

    public static void write(List<Entry> paint, CompoundTag tag) {
        if (paint.isEmpty()) return;
        ListTag list = new ListTag();
        for (Entry e : paint) {
            CompoundTag t = new CompoundTag();
            t.putIntArray("pos", new int[]{e.pos().getX(), e.pos().getY(), e.pos().getZ()});
            PaintEntry p = e.paint();
            t.putInt("color", p.color()); // with separate faces, what mod versions before 2 show
            if (p.glow()) t.putBoolean("glow", true);
            t.putString("block", BuiltInRegistries.BLOCK.getKey(p.block()).toString());
            if (p.faces() != null) t.put("faces", FacePaints.CODEC.encodeStart(NbtOps.INSTANCE, p.faces()).getOrThrow());
            list.add(t);
        }
        tag.put(KEY, list);
        tag.putInt(VERSION_KEY, VERSION);
    }

    /** Unknown blocks (a mod removed) and malformed entries are skipped, never fatal. */
    public static List<Entry> read(CompoundTag tag, HolderGetter<Block> blocks) {
        if (!tag.contains(KEY, Tag.TAG_LIST)) return List.of();
        List<Entry> out = new ArrayList<>();
        for (Tag t : tag.getList(KEY, Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int[] p = c.getIntArray("pos");
            ResourceLocation id = ResourceLocation.tryParse(c.getString("block"));
            if (p.length != 3 || id == null) continue;
            Optional<Block> block = blocks.get(ResourceKey.create(Registries.BLOCK, id)).map(h -> h.value());
            block.ifPresent(b -> out.add(new Entry(new BlockPos(p[0], p[1], p[2]), readPaint(c, b))));
        }
        return out;
    }

    /** Unreadable faces fall back to the one color that's saved with them. */
    private static PaintEntry readPaint(CompoundTag tag, Block block) {
        FacePaints faces = tag.contains("faces")
                ? FacePaints.CODEC.parse(NbtOps.INSTANCE, tag.get("faces")).result().orElse(FacePaints.NONE) : FacePaints.NONE;
        return faces.isEmpty() ? new PaintEntry(tag.getInt("color") & 0xFFFFFF, tag.getBoolean("glow"), block) : PaintEntry.ofFaces(faces, block);
    }

    /**
     * After a template is placed: paint the same spots, moved like its blocks (rotation, mirror,
     * offset) and only inside the area being placed (worldgen places structures piece by piece).
     * Only where the block matches what was saved, so processors that swap blocks leave no stray paint.
     */
    public static void place(ServerLevelAccessor accessor, List<Entry> paint, BlockPos offset, StructurePlaceSettings settings) {
        if (!PaintSettings.structurePaint) return;
        BoundingBox box = settings.getBoundingBox();
        for (Entry e : paint) {
            BlockPos pos = StructureTemplate.calculateRelativePosition(settings, e.pos()).offset(offset);
            if (box != null && !box.isInside(pos)) continue;
            BlockState state = accessor.getBlockState(pos);
            if (state.getBlock() != e.paint().block()) continue;
            // Mirror first, then rotate: the order vanilla uses for the blocks.
            PaintEntry turned = e.paint().turned(face -> settings.getRotation().rotate(settings.getMirror().mirror(face)));
            if (accessor instanceof ServerLevel level) {
                PaintManager.place(level, pos, turned); // syncs to players
            } else {
                // Worldgen: the chunk isn't finished yet; NeoForge carries its data over when it is.
                ChunkAccess chunk = accessor.getChunk(pos);
                ChunkPaintData data = Services.PLATFORM.getPaintData(chunk);
                data.put(pos, PaintManager.fit(turned, state));
                chunk.setUnsaved(true);
            }
        }
    }
}
