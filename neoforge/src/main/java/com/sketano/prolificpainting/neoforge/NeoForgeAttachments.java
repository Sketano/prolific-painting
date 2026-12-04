package com.sketano.prolificpainting.neoforge;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintCarry;
import com.sketano.prolificpainting.splotch.EntitySplotches;
import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Where NeoForge saves our data on chunks and entities. The IDs and codecs are a saved format:
 * renaming one makes existing worlds lose that paint. Fabric has its own attachment API with the
 * same codecs.
 */
public final class NeoForgeAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProlificPainting.MOD_ID);

    /** Paint saved on each chunk. Chunks with no paint save nothing. */
    public static final Supplier<AttachmentType<ChunkPaintData>> CHUNK_PAINT = ATTACHMENTS.register("chunk_paint",
            () -> AttachmentType.builder(ChunkPaintData::new)
                    .serialize(ChunkPaintData.CODEC, data -> !data.isEmpty())
                    .build());

    /** Paint splotches on an entity. Entities without splotches save nothing. Not kept through death. */
    public static final Supplier<AttachmentType<EntitySplotches>> SPLOTCHES = ATTACHMENTS.register("splotches",
            () -> AttachmentType.builder(EntitySplotches::new)
                    .serialize(EntitySplotches.CODEC, data -> !data.isEmpty())
                    .build());

    /** Paint carried by a falling block entity, put back where it lands. Saved with the entity. */
    public static final Supplier<AttachmentType<PaintCarry.CarriedPaint>> CARRIED_PAINT = ATTACHMENTS.register("carried_paint",
            () -> AttachmentType.builder(() -> new PaintCarry.CarriedPaint(0xFFFFFF, false))
                    .serialize(PaintCarry.CarriedPaint.CODEC)
                    .build());

    private NeoForgeAttachments() {}

    static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
