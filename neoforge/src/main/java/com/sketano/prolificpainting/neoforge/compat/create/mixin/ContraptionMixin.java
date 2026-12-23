package com.sketano.prolificpainting.neoforge.compat.create.mixin;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.neoforge.compat.create.ContraptionPaintHolder;
import com.sketano.prolificpainting.painted.StructurePaint;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Paint rides along with Create contraptions: noted when a block is taken into the contraption,
 * saved and sent to clients with it (so it's drawn painted while moving), and put back (turned like
 * the blocks) when the contraption becomes blocks again. Create has no API for extra per-block data,
 * so four small injections at its own capture, save, load and place steps.
 */
@Mixin(Contraption.class)
public abstract class ContraptionMixin implements ContraptionPaintHolder {
    @Shadow
    public BlockPos anchor;

    @Unique
    private Map<BlockPos, PaintEntry> prolificpainting$paint = new HashMap<>();

    @Override
    public Map<BlockPos, PaintEntry> prolificpainting$paint() {
        return prolificpainting$paint;
    }

    /**
     * Before Create removes the block from the world (which clears its paint there). The paint is
     * read where the block really is (the captured position): some contraptions, like pistons, pass
     * a shifted position here. It's stored under the same local key Create uses.
     */
    @Inject(method = "addBlock", at = @At("HEAD"))
    private void prolificpainting$capture(Level level, BlockPos pos, Pair<StructureTemplate.StructureBlockInfo, BlockEntity> capture, CallbackInfo ci) {
        if (!PaintSettings.createPaint || !(level instanceof ServerLevel server)) return;
        PaintEntry paint = PaintManager.get(server, capture.getKey().pos());
        if (paint != null) prolificpainting$paint.put(pos.subtract(anchor), paint);
    }

    @Inject(method = "writeNBT", at = @At("RETURN"))
    private void prolificpainting$save(HolderLookup.Provider registries, boolean spawnPacket, CallbackInfoReturnable<CompoundTag> cir) {
        if (prolificpainting$paint.isEmpty()) return;
        List<StructurePaint.Entry> entries = new ArrayList<>(prolificpainting$paint.size());
        prolificpainting$paint.forEach((pos, p) -> entries.add(new StructurePaint.Entry(pos, p)));
        StructurePaint.write(entries, cir.getReturnValue());
    }

    @Inject(method = "readNBT", at = @At("TAIL"))
    private void prolificpainting$load(Level level, CompoundTag tag, boolean spawnData, CallbackInfo ci) {
        Map<BlockPos, PaintEntry> paint = new HashMap<>();
        for (StructurePaint.Entry e : StructurePaint.read(tag, level.holderLookup(Registries.BLOCK))) {
            paint.put(e.pos(), e.paint());
        }
        prolificpainting$paint = paint;
    }

    /** After Create put the blocks back: paint them, only where the same block landed. */
    @Inject(method = "addBlocksToWorld", at = @At("TAIL"))
    private void prolificpainting$place(Level world, StructureTransform transform, CallbackInfo ci) {
        if (!(world instanceof ServerLevel server) || prolificpainting$paint.isEmpty()) return;
        prolificpainting$paint.forEach((local, paint) -> {
            BlockPos target = transform.apply(local);
            if (server.getBlockState(target).getBlock() == paint.block()) {
                // Mirror first, then rotate, around whichever axis: the order Create uses for the blocks.
                PaintManager.place(server, target, paint.turned(face -> transform.rotateFacing(transform.mirrorFacing(face))));
            }
        });
    }
}
