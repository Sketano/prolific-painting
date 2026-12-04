package com.sketano.prolificpainting.neoforge.mixin;

import com.sketano.prolificpainting.painted.StructurePaint;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Paint in structure templates. There is no NeoForge hook for templates, so four small injections
 * (all at the end of their method, nothing vanilla does is changed). Logic: {@link StructurePaint}.
 */
@Mixin(StructureTemplate.class)
public abstract class StructureTemplateMixin {
    @Unique
    private List<StructurePaint.Entry> prolificpainting$paint = List.of();

    @Inject(method = "fillFromWorld", at = @At("TAIL"))
    private void prolificpainting$capture(Level level, BlockPos corner, Vec3i size, boolean withEntities, @Nullable Block toIgnore, CallbackInfo ci) {
        prolificpainting$paint = StructurePaint.capture(level, corner, size);
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void prolificpainting$save(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        StructurePaint.write(prolificpainting$paint, cir.getReturnValue());
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void prolificpainting$load(HolderGetter<Block> blocks, CompoundTag tag, CallbackInfo ci) {
        prolificpainting$paint = StructurePaint.read(tag, blocks);
    }

    @Inject(method = "placeInWorld", at = @At("RETURN"))
    private void prolificpainting$place(ServerLevelAccessor level, BlockPos offset, BlockPos pivot, StructurePlaceSettings settings,
                                        RandomSource random, int flags, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !prolificpainting$paint.isEmpty()) StructurePaint.place(level, prolificpainting$paint, offset, settings);
    }
}
