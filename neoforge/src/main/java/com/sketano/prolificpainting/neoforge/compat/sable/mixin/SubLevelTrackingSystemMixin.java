package com.sketano.prolificpainting.neoforge.compat.sable.mixin;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.painting.PaintManager;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.system.SubLevelTrackingSystem;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sable sends a sub-level's chunks to a player through its own path, so the "chunk sent" event our
 * paint sync normally rides on never fires for them. Right after Sable sends them, we send their
 * paint the same way we do for normal chunks (chunks without paint send nothing).
 */
@Mixin(SubLevelTrackingSystem.class)
public abstract class SubLevelTrackingSystemMixin {
    @Inject(method = "sendFullSync", at = @At("TAIL"))
    private void prolificpainting$sendPaint(ServerPlayer player, ServerSubLevel subLevel, CustomPacketPayload extra, CallbackInfo ci) {
        if (!PaintSettings.sablePaint) return;
        for (PlotChunkHolder holder : subLevel.getPlot().getLoadedChunks()) {
            PaintManager.onChunkSent(player, holder.getChunk());
        }
    }
}
