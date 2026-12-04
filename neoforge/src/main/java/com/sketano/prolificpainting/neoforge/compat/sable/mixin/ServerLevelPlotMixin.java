package com.sketano.prolificpainting.neoforge.compat.sable.mixin;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.neoforge.ProlificPaintingNeoForge;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Saves a sub-level's paint ourselves. Sable 2.0.6 writes each plot chunk's mod data (NeoForge chunk
 * attachments) into the sub-level's top record instead of the chunk's own record, but reads it back
 * from the chunk's record, so it never comes back after a reload. We store our paint in each chunk's
 * record under our own key and restore it once Sable has loaded the chunks. If Sable fixes this, both
 * copies hold the same paint, so nothing breaks.
 */
@Mixin(ServerLevelPlot.class)
public abstract class ServerLevelPlotMixin {
    @Unique
    private static final String PAINT_KEY = ProlificPainting.MOD_ID + ":paint";

    @Inject(method = "save", at = @At("RETURN"))
    private void prolificpainting$savePaint(CallbackInfoReturnable<CompoundTag> cir) {
        if (!PaintSettings.sablePaint) return;
        ServerLevelPlot self = (ServerLevelPlot) (Object) this;
        CompoundTag chunks = cir.getReturnValue().getCompound("chunks");
        for (PlotChunkHolder holder : self.getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            if (!chunk.hasData(ProlificPaintingNeoForge.CHUNK_PAINT)) continue;
            ChunkPaintData data = chunk.getData(ProlificPaintingNeoForge.CHUNK_PAINT);
            if (data.isEmpty()) continue;
            CompoundTag chunkTag = chunks.getCompound(prolificpainting$key(self, holder.getPos()));
            if (chunkTag.isEmpty()) continue; // Sable didn't save this chunk
            RegistryAccess registries = chunk.getLevel().registryAccess();
            ChunkPaintData.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), data)
                    .resultOrPartial(error -> ProlificPainting.LOGGER.warn("Couldn't save paint in a sub-level chunk: {}", error))
                    .ifPresent(tag -> chunkTag.put(PAINT_KEY, tag));
        }
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void prolificpainting$loadPaint(CompoundTag tag, CallbackInfo ci) {
        ServerLevelPlot self = (ServerLevelPlot) (Object) this;
        CompoundTag chunks = tag.getCompound("chunks");
        for (PlotChunkHolder holder : self.getLoadedChunks()) {
            CompoundTag chunkTag = chunks.getCompound(prolificpainting$key(self, holder.getPos()));
            if (!chunkTag.contains(PAINT_KEY)) continue;
            LevelChunk chunk = holder.getChunk();
            RegistryAccess registries = chunk.getLevel().registryAccess();
            ChunkPaintData.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), chunkTag.get(PAINT_KEY))
                    .resultOrPartial(error -> ProlificPainting.LOGGER.warn("Couldn't load paint in a sub-level chunk: {}", error))
                    .ifPresent(data -> chunk.setData(ProlificPaintingNeoForge.CHUNK_PAINT, data));
        }
    }

    /** Sable's key for a chunk in its save: the chunk position relative to the plot, packed. */
    @Unique
    private static String prolificpainting$key(ServerLevelPlot plot, ChunkPos global) {
        ChunkPos local = plot.toLocal(global);
        return String.valueOf(ChunkPos.asLong(local.x, local.z));
    }
}
