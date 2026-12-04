package com.sketano.prolificpainting.gametest;

import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.platform.Services;
import com.sketano.prolificpainting.splotch.SplotchManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;

/**
 * Removing the last paint must also remove the saved record. Fabric saves every record it has, even
 * an empty one, so without this every chunk or mob that was ever painted would keep an empty entry
 * in the world file. Shared by both loaders.
 */
public final class SavedDataGameTests {
    private static final String EMPTY = "empty";
    private static final BlockPos A = new BlockPos(1, 1, 1);

    private SavedDataGameTests() {}

    @GameTest(template = EMPTY)
    public static void scrubbingLastPaintLeavesNoEmptyChunkRecord(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        BlockPos pos = helper.absolutePos(A);
        helper.assertTrue(PaintManager.paint(helper.getLevel(), pos, 0x00FF00), "The stone should take paint");
        helper.assertTrue(PaintManager.clear(helper.getLevel(), pos), "Scrubbing should remove the paint");

        // Another test may have paint in the same chunk; what must never remain is an empty record.
        ChunkPaintData data = Services.PLATFORM.findPaintData(helper.getLevel().getChunkAt(pos));
        helper.assertTrue(data == null || !data.isEmpty(), "A chunk whose paint is all gone must not keep an empty paint record");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void washingLastSplotchLeavesNoEntityRecord(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, A.above());
        helper.assertTrue(SplotchManager.splotch(pig, 0x0000FF, false), "The pig should take a splotch");
        helper.assertTrue(savesSplotches(pig), "A splotched pig should save its splotches");

        SplotchManager.clear(pig);
        helper.assertTrue(!Services.PLATFORM.hasSplotches(pig), "The splotch should be gone");
        helper.assertTrue(!savesSplotches(pig), "A pig with no splotches left must not save a splotch record");
        helper.succeed();
    }

    /** True if the entity's saved data mentions our splotch attachment (each loader nests it differently). */
    private static boolean savesSplotches(Pig pig) {
        return pig.saveWithoutId(new CompoundTag()).toString().contains("prolificpainting:splotches");
    }
}
