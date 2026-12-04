package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.network.FallingPaintPayload;
import com.sketano.prolificpainting.painting.PaintEntry;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.jetbrains.annotations.Nullable;

/** Paint of falling block entities the server told us about, by entity id. Render thread only. */
public final class ClientFallingPaint {
    private ClientFallingPaint() {}

    private static final Int2ObjectMap<FallingPaintPayload> PAINT = new Int2ObjectOpenHashMap<>();

    public static void handle(FallingPaintPayload payload) {
        PAINT.put(payload.entityId(), payload);
    }

    /** The paint to draw a falling block with, or null. */
    @Nullable
    public static PaintEntry get(FallingBlockEntity entity) {
        if (PAINT.isEmpty()) return null;
        FallingPaintPayload paint = PAINT.get(entity.getId());
        return paint == null ? null : new PaintEntry(paint.color() & 0xFFFFFF, paint.glow(), entity.getBlockState().getBlock());
    }

    public static void forget(Entity entity) {
        if (!PAINT.isEmpty()) PAINT.remove(entity.getId());
    }

    public static void clear() {
        PAINT.clear();
    }
}
