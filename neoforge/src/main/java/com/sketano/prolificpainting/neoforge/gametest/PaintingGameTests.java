package com.sketano.prolificpainting.neoforge.gametest;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.tools.PaintLoad;
import com.sketano.prolificpainting.cauldron.PaintCauldronBlock;
import com.sketano.prolificpainting.color.PaintColors;
import com.sketano.prolificpainting.painting.PaintManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Server-side tests of the painting loop, using a fake player that clicks like a real one
 * (so the NeoForge event wiring is tested too, not just our logic).
 * Run with: gradlew :neoforge:runGameTestServer
 */
@GameTestHolder(ProlificPainting.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PaintingGameTests {
    private static final String EMPTY = "empty";
    private static final BlockPos A = new BlockPos(1, 1, 1);
    private static final BlockPos B = new BlockPos(3, 1, 1);

    private PaintingGameTests() {}

    /** Right-clicks the top of a block, exactly like a player would. */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos relative, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos pos = helper.absolutePos(relative);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static ItemStack paintedBrush(int strokes) {
        ItemStack brush = new ItemStack(Items.BRUSH);
        brush.set(ModContent.paint.get(), new PaintLoad(0xFF0000, "red", false, strokes));
        return brush;
    }

    @GameTest(template = EMPTY)
    public static void dyeTurnsWaterIntoPaint(GameTestHelper helper) {
        helper.setBlock(A, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        ItemStack dye = new ItemStack(Items.YELLOW_DYE, 2);
        click(helper, player(helper), A, dye);

        helper.assertBlockState(A, s -> s.is(ModContent.paintCauldron.get())
                        && s.getValue(LayeredCauldronBlock.LEVEL) == 3
                        && s.getValue(PaintCauldronBlock.COLOR) == PaintColors.indexOf(DyeColor.YELLOW),
                () -> "Expected a full yellow paint cauldron");
        helper.assertTrue(dye.getCount() == 1, "One dye should be used up");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void brushDipsAndPaints(GameTestHelper helper) {
        helper.setBlock(A, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 1, PaintColors.indexOf(DyeColor.BLUE), false));
        helper.setBlock(B, Blocks.STONE);
        ServerPlayer player = player(helper);
        ItemStack brush = new ItemStack(Items.BRUSH);

        click(helper, player, A, brush);
        PaintLoad paint = brush.get(ModContent.paint.get());
        helper.assertTrue(paint != null && paint.amount() == PaintSettings.strokesPerDip, "Brush should be loaded with a full dip");
        helper.assertBlockPresent(Blocks.CAULDRON, A); // last level used up

        click(helper, player, B, brush); // right after dipping: cooldown, no paint yet
        helper.assertFalse(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(B)), "Brush shouldn't paint right after dipping");
        player.getCooldowns().removeCooldown(Items.BRUSH); // as if the cooldown ran out

        click(helper, player, B, brush);
        helper.assertTrue(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(B)), "Stone should be painted");
        helper.assertTrue(brush.get(ModContent.paint.get()).amount() == PaintSettings.strokesPerDip - 1, "One stroke used");

        click(helper, player, B, brush); // same color again: free
        helper.assertTrue(brush.get(ModContent.paint.get()).amount() == PaintSettings.strokesPerDip - 1, "Repainting the same color is free");
        helper.succeed();
    }

    private static ItemStack paintedBrush() {
        ItemStack brush = new ItemStack(Items.BRUSH);
        brush.set(ModContent.paint.get(), new PaintLoad(PaintColors.rgb(PaintColors.indexOf(DyeColor.RED)), DyeColor.RED.getName(), false, 10));
        return brush;
    }

    /** Blocks with their own right-click action get it; the brush doesn't paint them. */
    @GameTest(template = EMPTY)
    public static void interactiveBlockGetsTheClick(GameTestHelper helper) {
        helper.setBlock(A, Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        ServerPlayer player = player(helper);
        click(helper, player, A, paintedBrush());
        helper.assertBlockProperty(A, net.minecraft.world.level.block.LeverBlock.POWERED, true);
        helper.assertFalse(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(A)), "The lever should flip, not get painted");
        helper.succeed();
    }

    /** Sneaking skips the block's action (like vanilla), so the brush paints it. */
    @GameTest(template = EMPTY)
    public static void sneakingPaintsInteractiveBlock(GameTestHelper helper) {
        helper.setBlock(A, Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        ServerPlayer player = player(helper);
        player.setShiftKeyDown(true);
        click(helper, player, A, paintedBrush());
        helper.assertBlockProperty(A, net.minecraft.world.level.block.LeverBlock.POWERED, false);
        helper.assertTrue(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(A)), "Sneaking should paint the lever");
        helper.succeed();
    }

    /** Machines that click like a player (Create's deployer) paint one roller stroke per click. */
    @GameTest(template = EMPTY)
    public static void fakePlayerRollerPaintsPerClick(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        ServerPlayer fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        fake.setGameMode(GameType.SURVIVAL);
        ItemStack roller = new ItemStack(ModContent.paintRoller.get());
        roller.set(ModContent.paint.get(), new PaintLoad(PaintColors.rgb(PaintColors.indexOf(DyeColor.BLUE)), DyeColor.BLUE.getName(), false, 50));
        BlockPos pos = helper.absolutePos(A);
        fake.moveTo(pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, 0, 90);
        click(helper, fake, A, roller);
        helper.assertTrue(PaintManager.isPainted(helper.getLevel(), pos), "A deployer-style click with a roller should paint");
        helper.succeed();
    }

    /** Sneaking with a roller paints a block that has its own action (it used to do nothing). */
    @GameTest(template = EMPTY)
    public static void sneakingRollerPaintsInteractiveBlock(GameTestHelper helper) {
        helper.setBlock(A, Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        ServerPlayer fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        fake.setGameMode(GameType.SURVIVAL);
        fake.setShiftKeyDown(true);
        ItemStack roller = new ItemStack(ModContent.paintRoller.get());
        roller.set(ModContent.paint.get(), new PaintLoad(PaintColors.rgb(PaintColors.indexOf(DyeColor.BLUE)), DyeColor.BLUE.getName(), false, 50));
        BlockPos pos = helper.absolutePos(A);
        fake.moveTo(pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, 0, 90);
        click(helper, fake, A, roller);
        fake.setShiftKeyDown(false);
        helper.assertBlockProperty(A, net.minecraft.world.level.block.LeverBlock.POWERED, false);
        helper.assertTrue(PaintManager.isPainted(helper.getLevel(), pos), "Sneaking with a roller should paint the lever");
        helper.succeed();
    }

    /** A tool that still has paint takes the new color when dipped; no washing needed first. */
    @GameTest(template = EMPTY)
    public static void dippingSwitchesColor(GameTestHelper helper) {
        helper.setBlock(A, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 3, PaintColors.indexOf(DyeColor.BLUE), false));
        ServerPlayer player = player(helper);
        ItemStack[] tools = {new ItemStack(Items.BRUSH), new ItemStack(ModContent.paintRoller.get())};
        for (ItemStack tool : tools) {
            tool.set(ModContent.paint.get(), new PaintLoad(PaintColors.rgb(PaintColors.indexOf(DyeColor.RED)), DyeColor.RED.getName(), false, 5));
            click(helper, player, A, tool);
            PaintLoad paint = tool.get(ModContent.paint.get());
            helper.assertTrue(paint != null && paint.color() == PaintColors.rgb(PaintColors.indexOf(DyeColor.BLUE))
                    && paint.amount() == com.sketano.prolificpainting.tools.PaintTools.capacity(tool), tool.getItem() + " should now hold a full dip of blue");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void lastStrokeEmptiesBrush(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        ItemStack brush = paintedBrush(1);
        click(helper, player(helper), A, brush);
        helper.assertFalse(brush.has(ModContent.paint.get()), "Brush should be dry after its last stroke");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void waterCauldronWashesBrush(GameTestHelper helper) {
        helper.setBlock(A, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        ItemStack brush = paintedBrush(10);
        click(helper, player(helper), A, brush);
        helper.assertFalse(brush.has(ModContent.paint.get()), "Brush should be clean");
        helper.assertBlockProperty(A, LayeredCauldronBlock.LEVEL, 1);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void doorPaintsBothHalves(GameTestHelper helper) {
        helper.setBlock(B.below(), Blocks.STONE);
        helper.setBlock(B, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(B.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        PaintManager.paint(helper.getLevel(), helper.absolutePos(B), 0x00FF00);
        helper.assertTrue(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(B.above())), "Upper half should be painted too");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void wetSpongeScrubsAndLasts(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(A), 0x00FF00);
        ServerPlayer player = player(helper);
        ItemStack sponge = new ItemStack(Items.WET_SPONGE);
        click(helper, player, A, sponge);
        helper.assertFalse(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(A)), "Paint should be scrubbed off");
        helper.assertTrue(sponge.getCount() == 1, "The wet sponge isn't used up");
        helper.succeed();
    }

    /** Regression: potting a flower used to wipe the pot's paint (the block changes to a "potted" block). */
    @GameTest(template = EMPTY)
    public static void flowerPotKeepsPaint(GameTestHelper helper) {
        helper.setBlock(A.below(), Blocks.STONE);
        helper.setBlock(A, Blocks.FLOWER_POT);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(A), 0x00FF00);
        ServerPlayer player = player(helper);
        click(helper, player, A, new ItemStack(Items.POPPY));
        helper.assertBlockPresent(Blocks.POTTED_POPPY, A);
        helper.assertTrue(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(A)), "Pot should stay painted with a flower in it");
        click(helper, player, A, ItemStack.EMPTY); // take the flower back out
        helper.assertBlockPresent(Blocks.FLOWER_POT, A);
        helper.assertTrue(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(A)), "Pot should stay painted after removing the flower");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void replacingGrassClearsPaint(GameTestHelper helper) {
        helper.setBlock(A.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(A, Blocks.SHORT_GRASS);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(A), 0x00FF00);
        helper.setBlock(A, Blocks.STONE); // placed straight into the grass's spot
        helper.assertFalse(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(A)), "A block placed into replaceable grass must not inherit its paint");
        helper.succeed();
    }

    /** Regression: a water bucket used to fall through and pour water over the paint. */
    @GameTest(template = EMPTY)
    public static void bucketsDontTouchPaintCauldrons(GameTestHelper helper) {
        helper.setBlock(A, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 1, PaintColors.indexOf(DyeColor.BLUE), false));
        ServerPlayer player = player(helper);
        for (ItemStack stack : new ItemStack[]{new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.LAVA_BUCKET), new ItemStack(Items.BUCKET), new ItemStack(Items.GLASS_BOTTLE)}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos pos = helper.absolutePos(A);
            var result = player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
            helper.assertTrue(result == net.minecraft.world.InteractionResult.FAIL, stack.getItem() + " should be blocked, got " + result);
        }
        helper.assertBlockState(A, s -> s.is(ModContent.paintCauldron.get()) && s.getValue(PaintCauldronBlock.COLOR) == PaintColors.indexOf(DyeColor.BLUE),
                () -> "Paint cauldron should be untouched");
        helper.succeed();
    }

    /** Regression: filling a painted cauldron used to wipe its paint (the block changes to a water cauldron). */
    @GameTest(template = EMPTY)
    public static void paintedCauldronKeepsPaintWhenFilled(GameTestHelper helper) {
        helper.setBlock(A, Blocks.CAULDRON);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(A), 0x00FF00);
        click(helper, player(helper), A, new ItemStack(Items.WATER_BUCKET));
        helper.assertBlockPresent(Blocks.WATER_CAULDRON, A);
        helper.assertTrue(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(A)), "Cauldron should still be painted after filling");
        helper.succeed();
    }

    /** Regression: dipping in creative didn't use up paint (vanilla cauldrons drain in creative too). */
    @GameTest(template = EMPTY)
    public static void creativeDipUsesPaint(GameTestHelper helper) {
        helper.setBlock(A, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 3, PaintColors.indexOf(DyeColor.RED), false));
        ServerPlayer player = player(helper);
        player.setGameMode(GameType.CREATIVE);
        click(helper, player, A, new ItemStack(Items.BRUSH));
        helper.assertBlockProperty(A, LayeredCauldronBlock.LEVEL, 2);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void replacedBlockLosesPaint(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(A), 0x00FF00);
        helper.setBlock(A, Blocks.AIR);
        helper.setBlock(A, Blocks.STONE);
        helper.assertFalse(PaintManager.isPainted(helper.getLevel(), helper.absolutePos(A)), "New block must not inherit old paint");
        helper.succeed();
    }

    private static final String EMPTY_LARGE = "empty_large";

    /** Sand turns into a falling entity (its spot becomes air): the paint rides along and lands with it. */
    @GameTest(template = EMPTY_LARGE, timeoutTicks = 100)
    public static void fallingSandKeepsPaint(GameTestHelper helper) {
        BlockPos floor = new BlockPos(2, 0, 2), start = new BlockPos(2, 5, 2), landing = new BlockPos(2, 1, 2);
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(start, Blocks.SAND); // schedules its fall a couple of ticks later
        int lime = PaintColors.rgb(PaintColors.indexOf(DyeColor.LIME));
        PaintManager.paint(helper.getLevel(), helper.absolutePos(start), lime, true);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.SAND, landing);
            var paint = PaintManager.get(helper.getLevel(), helper.absolutePos(landing));
            helper.assertTrue(paint != null && paint.color() == (lime & 0xFFFFFF) && paint.glow(), "Landed sand should keep its glowing lime paint");
            helper.assertTrue(PaintManager.get(helper.getLevel(), helper.absolutePos(start)) == null, "No paint left where it fell from");
        });
    }

    /** A painted sapling grows into a tree painted the same color (logs and leaves; the dirt below stays plain). */
    @GameTest(template = EMPTY_LARGE, timeoutTicks = 40)
    public static void paintedSaplingGrowsPaintedTree(GameTestHelper helper) {
        BlockPos dirt = new BlockPos(4, 0, 4), sapling = new BlockPos(4, 1, 4);
        helper.setBlock(dirt, Blocks.DIRT);
        helper.setBlock(sapling, Blocks.BIRCH_SAPLING);
        int red = PaintColors.rgb(PaintColors.indexOf(DyeColor.RED));
        var level = helper.getLevel();
        PaintManager.paint(level, helper.absolutePos(sapling), red, false);
        var state = helper.getBlockState(sapling).setValue(net.minecraft.world.level.block.SaplingBlock.STAGE, 1);
        ((net.minecraft.world.level.block.SaplingBlock) Blocks.BIRCH_SAPLING).advanceTree(level, helper.absolutePos(sapling), state, level.getRandom());
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.BIRCH_LOG, sapling.above());
            helper.assertTrue(PaintManager.get(level, helper.absolutePos(sapling)) != null, "Bottom log should be painted");
            helper.assertTrue(PaintManager.get(level, helper.absolutePos(sapling.above(2))) != null, "Trunk should be painted");
            boolean leafPainted = false;
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(2, 3, 2), new BlockPos(6, 8, 6))) {
                if (helper.getBlockState(pos).is(Blocks.BIRCH_LEAVES) && PaintManager.get(level, helper.absolutePos(pos)) != null) {
                    leafPainted = true;
                    break;
                }
            }
            helper.assertTrue(leafPainted, "Leaves should be painted");
            helper.assertTrue(PaintManager.get(level, helper.absolutePos(dirt)) == null, "Ground below stays plain");
        });
    }

    /** Maps show paint: a painted block reports its dye's map color; glass (not on maps) stays hidden. */
    @GameTest(template = EMPTY)
    public static void paintedBlocksShowOnMaps(GameTestHelper helper) {
        BlockPos stone = new BlockPos(1, 1, 1), glass = new BlockPos(2, 1, 1);
        helper.setBlock(stone, Blocks.STONE);
        helper.setBlock(glass, Blocks.GLASS);
        var level = helper.getLevel();
        int red = PaintColors.rgb(PaintColors.indexOf(DyeColor.RED));
        PaintManager.paint(level, helper.absolutePos(stone), red, false);
        PaintManager.paint(level, helper.absolutePos(glass), red, false);
        helper.assertTrue(level.getBlockState(helper.absolutePos(stone)).getMapColor(level, helper.absolutePos(stone)) == DyeColor.RED.getMapColor(),
                "Painted stone should be red on maps");
        helper.assertTrue(level.getBlockState(helper.absolutePos(glass)).getMapColor(level, helper.absolutePos(glass)) == net.minecraft.world.level.material.MapColor.NONE,
                "Glass stays off maps");
        PaintManager.clear(level, helper.absolutePos(stone));
        helper.assertTrue(level.getBlockState(helper.absolutePos(stone)).getMapColor(level, helper.absolutePos(stone)) == net.minecraft.world.level.material.MapColor.STONE,
                "Scrubbed stone is stone-gray again");
        helper.succeed();
    }

    /** Every tool's recipe has a recipe-book unlock (picking up its main ingredient), and each one loaded. */
    @GameTest(template = EMPTY)
    public static void recipeUnlocksLoad(GameTestHelper helper) {
        var advancements = helper.getLevel().getServer().getAdvancements();
        for (String tool : new String[] {"paint_roller", "spray_can", "palette", "paint_bucket", "paint_gun"}) {
            helper.assertTrue(advancements.get(ProlificPainting.id("recipes/tools/" + tool)) != null, "Missing recipe unlock for " + tool);
        }
        helper.succeed();
    }
}
