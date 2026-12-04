package com.sketano.prolificpainting.fabric;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintCarry;
import com.sketano.prolificpainting.splotch.EntitySplotches;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/**
 * Where Fabric saves our data on chunks and entities. Same IDs and codecs as NeoForgeAttachments:
 * these are a saved format, and renaming one makes existing worlds lose that paint.
 *
 * <p>Unlike NeoForge, Fabric saves every value that is attached, even an empty one, so shared code
 * removes a record once it's empty (PlatformHelper.removePaintData / removeSplotches).
 */
final class FabricAttachments {
    /** Paint saved on each chunk. Also carried from a generating chunk to the finished one (worldgen structures). */
    static final AttachmentType<ChunkPaintData> CHUNK_PAINT = AttachmentRegistry.<ChunkPaintData>builder()
            .persistent(ChunkPaintData.CODEC)
            .initializer(ChunkPaintData::new)
            .buildAndRegister(ProlificPainting.id("chunk_paint"));

    /** Paint splotches on an entity. Not kept through death (as on NeoForge). */
    static final AttachmentType<EntitySplotches> SPLOTCHES = AttachmentRegistry.<EntitySplotches>builder()
            .persistent(EntitySplotches.CODEC)
            .initializer(EntitySplotches::new)
            .buildAndRegister(ProlificPainting.id("splotches"));

    /** Paint carried by a falling block entity, put back where it lands. Saved with the entity. */
    static final AttachmentType<PaintCarry.CarriedPaint> CARRIED_PAINT = AttachmentRegistry.<PaintCarry.CarriedPaint>builder()
            .persistent(PaintCarry.CarriedPaint.CODEC)
            .buildAndRegister(ProlificPainting.id("carried_paint"));

    private FabricAttachments() {}

    /** Loads this class, which registers the types above. Call once from the mod initializer. */
    static void register() {}
}
