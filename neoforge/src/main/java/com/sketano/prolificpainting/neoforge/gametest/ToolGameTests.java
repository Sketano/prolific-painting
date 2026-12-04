package com.sketano.prolificpainting.neoforge.gametest;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.cauldron.PaintCauldronBlock;
import com.sketano.prolificpainting.bucket.BucketContents;
import com.sketano.prolificpainting.bucket.PaintBucketBlock;
import com.sketano.prolificpainting.color.PaintColors;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.palette.PaletteContents;
import com.sketano.prolificpainting.platform.Services;
import com.sketano.prolificpainting.tools.PaintLoad;
import com.sketano.prolificpainting.tools.held.HeldTools;
import com.sketano.prolificpainting.splotch.SplotchManager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tests for the Phase 2 tools: roller, glow paint, palette, spray can. */
@GameTestHolder(ProlificPainting.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ToolGameTests {
    private static final String ROOM = "empty_large"; // 9×9×9

    private ToolGameTests() {}

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    /** Puts the player at a spot (relative to the test), looking straight south (+z). */
    private static void standLookingSouth(GameTestHelper helper, ServerPlayer player, BlockPos relative) {
        BlockPos abs = helper.absolutePos(relative);
        player.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
    }

    private static void clickFace(GameTestHelper helper, ServerPlayer player, BlockPos relative, Direction face, ItemStack stack, InteractionHand hand) {
        player.setItemInHand(hand, stack);
        BlockPos pos = helper.absolutePos(relative);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, hand, hit);
    }

    private static boolean painted(GameTestHelper helper, BlockPos relative) {
        return PaintManager.isPainted(helper.getLevel(), helper.absolutePos(relative));
    }

    private static PaintEntry entry(GameTestHelper helper, BlockPos relative) {
        BlockPos pos = helper.absolutePos(relative);
        return Services.PLATFORM.getPaintData(helper.getLevel().getChunkAt(pos)).get(pos);
    }

    private static void wall(GameTestHelper helper, int z, int fromX, int toX, int fromY, int toY) {
        for (int x = fromX; x <= toX; x++) for (int y = fromY; y <= toY; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
    }

    private static ItemStack loaded(net.minecraft.world.item.Item item, int amount) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModContent.paint.get(), new PaintLoad(0x3355FF, "blue", false, amount));
        return stack;
    }

    /** Roller and spray can work through "use" (held right-click), so tests aim the player and use the item. */
    private static void useLookingSouth(GameTestHelper helper, ServerPlayer player, BlockPos standAt, ItemStack stack) {
        standLookingSouth(helper, player, standAt);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        HeldTools.setHolding(player, true, InteractionHand.MAIN_HAND); // button down: first action happens right away
        HeldTools.setHolding(player, false, InteractionHand.MAIN_HAND);
    }

    @GameTest(template = ROOM)
    public static void rollerPaints3x3(GameTestHelper helper) {
        wall(helper, 4, 1, 7, 1, 5);
        ItemStack roller = loaded(ModContent.paintRoller.get(), 100);
        useLookingSouth(helper, player(helper), new BlockPos(4, 1, 1), roller); // eyes at y≈2.6 → aims at (4,2,4)

        for (int x = 3; x <= 5; x++) for (int y = 1; y <= 3; y++) {
            helper.assertTrue(painted(helper, new BlockPos(x, y, 4)), "Patch block " + x + "," + y + " should be painted");
        }
        helper.assertFalse(painted(helper, new BlockPos(2, 2, 4)), "Outside the 3x3 should stay clean");
        helper.assertTrue(roller.get(ModContent.paint.get()).amount() == 91, "9 strokes should be used");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void silkTouchDropsPaintedBlock(GameTestHelper helper) {
        BlockPos rel = new BlockPos(4, 1, 4);
        for (boolean silk : new boolean[]{true, false}) {
            helper.setBlock(rel, Blocks.STONE);
            com.sketano.prolificpainting.painting.PaintManager.paint(helper.getLevel(), helper.absolutePos(rel), 0x80C71F, true);
            ServerPlayer player = player(helper);
            ItemStack pick = new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
            if (silk) pick.enchant(helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, pick);
            player.gameMode.destroyBlock(helper.absolutePos(rel));
            var drops = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(helper.absolutePos(rel)).inflate(2));
            helper.assertTrue(drops.size() == 1, "One drop expected, got " + drops.size());
            var painted = drops.get(0).getItem().get(ModContent.paintedBlock.get());
            if (silk) {
                helper.assertTrue(painted != null && painted.color() == 0x80C71F && painted.glow(), "Silk Touch should keep the paint");
            } else {
                helper.assertTrue(painted == null, "A normal pickaxe should drop it plain");
            }
            drops.forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void placingPaintedBlockPaintsIt(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);
        ServerPlayer player = player(helper);
        standLookingSouth(helper, player, new BlockPos(4, 1, 2));
        ItemStack bricks = new ItemStack(net.minecraft.world.item.Items.BRICKS, 2);
        bricks.set(ModContent.paintedBlock.get(), new com.sketano.prolificpainting.painted.PaintedBlock(0x3AB3DA, false));
        clickFace(helper, player, new BlockPos(4, 1, 4), Direction.UP, bricks, InteractionHand.MAIN_HAND);
        helper.assertBlockPresent(Blocks.BRICKS, new BlockPos(4, 2, 4));
        var entry = entry(helper, new BlockPos(4, 2, 4));
        helper.assertTrue(entry != null && entry.color() == 0x3AB3DA, "The placed block should carry the item's paint");
        helper.assertTrue(bricks.getCount() == 1, "One block used");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void structuresKeepPaint(GameTestHelper helper) {
        var level = helper.getLevel();
        // A 3x1x2 area at (1,1,1): two painted blocks, one plain.
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.BRICKS);
        helper.setBlock(new BlockPos(1, 1, 2), Blocks.STONE);
        com.sketano.prolificpainting.painting.PaintManager.paint(level, helper.absolutePos(new BlockPos(1, 1, 1)), 0xB02E26, false);
        com.sketano.prolificpainting.painting.PaintManager.paint(level, helper.absolutePos(new BlockPos(3, 1, 1)), 0x3C44AA, true);

        var saved = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
        saved.fillFromWorld(level, helper.absolutePos(new BlockPos(1, 1, 1)), new net.minecraft.core.Vec3i(3, 1, 2), false, null);
        net.minecraft.nbt.CompoundTag tag = saved.save(new net.minecraft.nbt.CompoundTag());
        helper.assertTrue(tag.contains("prolificpainting:paint"), "Saved structure should contain its paint");

        var loaded = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
        loaded.load(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK), tag);
        var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings()
                .setRotation(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
        BlockPos at = helper.absolutePos(new BlockPos(6, 3, 1));
        loaded.placeInWorld(level, at, at, settings, level.getRandom(), 2);

        // Clockwise 90: (x, y, z) -> (-z, y, x) around the placement corner.
        BlockPos stone = at.offset(0, 0, 0), bricks = at.offset(0, 0, 2), plain = at.offset(-1, 0, 0);
        helper.assertTrue(level.getBlockState(bricks).is(Blocks.BRICKS), "Bricks should be placed where rotation puts them");
        var a = com.sketano.prolificpainting.painting.PaintManager.get(level, stone);
        var b = com.sketano.prolificpainting.painting.PaintManager.get(level, bricks);
        helper.assertTrue(a != null && a.color() == 0xB02E26, "Painted stone should keep its paint after placing");
        helper.assertTrue(b != null && b.color() == 0x3C44AA && b.glow(), "Glowing paint should survive too");
        helper.assertTrue(com.sketano.prolificpainting.painting.PaintManager.get(level, plain) == null, "Plain block stays plain");
        helper.succeed();
    }

    /** Create and Sable move blocks without neighbor updates; paint must not stay behind and come back. */
    @GameTest(template = ROOM)
    public static void movedBlockLeavesNoPaintBehind(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlock(pos, Blocks.STONE.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        com.sketano.prolificpainting.painting.PaintManager.paint(level, pos, 0xB02E26, false);
        int quiet = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), quiet);   // moved away, no neighbor updates
        level.setBlock(pos, Blocks.STONE.defaultBlockState(), quiet); // a plain block of the same kind arrives
        helper.assertTrue(com.sketano.prolificpainting.painting.PaintManager.get(level, pos) == null, "Old paint shouldn't come back");
        helper.succeed();
    }

    /**
     * Blocks a piston pushes keep their paint where they land (Sketano, Dec 4); the unpainted piston's
     * head stays plain, and a sticky piston pulling a block back carries its paint too.
     */
    @GameTest(template = ROOM, timeoutTicks = 80)
    public static void pistonCarriesPushedPaint(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos piston = new BlockPos(4, 1, 4);
        BlockPos head = piston.above();
        BlockPos first = head.above();
        BlockPos power = piston.east();
        int red = 0xB02E26, blue = 0x3C44AA;
        helper.setBlock(piston, Blocks.STICKY_PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, Direction.UP));
        helper.setBlock(head, Blocks.STONE);
        helper.setBlock(first, Blocks.OAK_PLANKS);
        PaintManager.paint(level, helper.absolutePos(head), red, false);
        PaintManager.paint(level, helper.absolutePos(first), blue, true);
        helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertBlockPresent(Blocks.PISTON_HEAD, head);
                    helper.assertBlockPresent(Blocks.STONE, first);
                    helper.assertBlockPresent(Blocks.OAK_PLANKS, first.above());
                    helper.assertTrue(PaintManager.get(level, helper.absolutePos(head)) == null, "Plain piston's head shouldn't get paint");
                    assertPaint(helper, first, red, false, "pushed stone");
                    assertPaint(helper, first.above(), blue, true, "pushed planks");
                })
                .thenExecute(() -> helper.setBlock(power, Blocks.AIR))
                .thenWaitUntil(() -> {
                    helper.assertBlockPresent(Blocks.STONE, head); // pulled back by the sticky piston
                    assertPaint(helper, head, red, false, "pulled stone");
                    helper.assertTrue(PaintManager.get(level, helper.absolutePos(first)) == null, "Paint left behind where the stone was");
                })
                .thenSucceed();
    }

    private static void assertPaint(GameTestHelper helper, BlockPos relative, int color, boolean glow, String what) {
        PaintEntry paint = PaintManager.get(helper.getLevel(), helper.absolutePos(relative));
        helper.assertTrue(paint != null && paint.color() == color && paint.glow() == glow, "Paint missing or wrong on " + what);
    }

    /** GitHub #2: a painted piston's head wears its paint, and the base keeps it after retracting. */
    @GameTest(template = ROOM, timeoutTicks = 60)
    public static void paintedPistonKeepsPaint(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos piston = new BlockPos(4, 1, 4);
        BlockPos head = piston.above();
        BlockPos power = piston.east();
        int red = 0xB02E26;
        helper.setBlock(piston, Blocks.STICKY_PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, Direction.UP));
        PaintManager.paint(level, helper.absolutePos(piston), red, true);
        helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertBlockPresent(Blocks.PISTON_HEAD, head);
                    PaintEntry onHead = PaintManager.get(level, helper.absolutePos(head));
                    helper.assertTrue(onHead != null && onHead.color() == red && onHead.glow(), "Piston head should wear the piston's paint");
                })
                .thenExecute(() -> helper.setBlock(power, Blocks.AIR))
                .thenWaitUntil(() -> {
                    helper.assertBlockPresent(Blocks.AIR, head);
                    helper.assertBlockPresent(Blocks.STICKY_PISTON, piston); // not the moving stand-in any more
                    helper.assertBlockProperty(piston, net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED, false);
                    PaintEntry onBase = PaintManager.get(level, helper.absolutePos(piston));
                    helper.assertTrue(onBase != null && onBase.color() == red && onBase.glow(), "Piston should keep its paint after retracting");
                })
                .thenSucceed();
    }

    /** Stands in for a claim mod: cancels block-place events on one block. */
    @GameTest(template = ROOM)
    public static void rollerRespectsClaims(GameTestHelper helper) {
        wall(helper, 4, 1, 7, 1, 5);
        BlockPos claimed = helper.absolutePos(new BlockPos(5, 2, 4));
        java.util.function.Consumer<net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(claimed)) event.setCanceled(true);
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(claim);
        try {
            useLookingSouth(helper, player(helper), new BlockPos(4, 1, 1), loaded(ModContent.paintRoller.get(), 100));
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.assertFalse(painted(helper, new BlockPos(5, 2, 4)), "A claimed block shouldn't be painted");
        helper.assertTrue(painted(helper, new BlockPos(3, 2, 4)), "Unclaimed neighbours still get painted");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void rollerSkipsCoveredFaces(GameTestHelper helper) {
        wall(helper, 4, 1, 7, 1, 5);
        helper.setBlock(new BlockPos(5, 2, 3), Blocks.STONE); // covers the front of (5,2,4)
        useLookingSouth(helper, player(helper), new BlockPos(4, 1, 1), loaded(ModContent.paintRoller.get(), 100));
        helper.assertFalse(painted(helper, new BlockPos(5, 2, 4)), "A block hidden behind another shouldn't be painted");
        helper.assertTrue(painted(helper, new BlockPos(3, 2, 4)), "Exposed neighbours still get painted");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void rollerReachesFurther(GameTestHelper helper) {
        wall(helper, 7, 2, 6, 1, 4);
        ServerPlayer player = player(helper);
        // Standing at (4,1,1): eyes ~5.5 blocks from the wall, past normal reach (4.5).
        ItemStack roller = loaded(ModContent.paintRoller.get(), 100);
        useLookingSouth(helper, player, new BlockPos(4, 1, 1), roller);
        helper.assertTrue(painted(helper, new BlockPos(4, 2, 7)), "Roller should reach the wall with its bonus reach");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void glowInkMakesGlowPaint(GameTestHelper helper) {
        BlockPos cauldron = new BlockPos(2, 1, 2), stone = new BlockPos(4, 1, 2);
        helper.setBlock(cauldron, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 3, PaintColors.indexOf(DyeColor.LIME), false));
        helper.setBlock(stone, Blocks.STONE);
        ServerPlayer player = player(helper);

        clickFace(helper, player, cauldron, Direction.UP, new ItemStack(Items.GLOW_INK_SAC), InteractionHand.MAIN_HAND);
        helper.assertBlockProperty(cauldron, PaintCauldronBlock.GLOW, true);

        ItemStack brush = new ItemStack(Items.BRUSH);
        clickFace(helper, player, cauldron, Direction.UP, brush, InteractionHand.MAIN_HAND);
        helper.assertTrue(brush.get(ModContent.paint.get()).glow(), "Brush should carry glow paint");
        player.getCooldowns().removeCooldown(Items.BRUSH); // skip the after-dip cooldown
        clickFace(helper, player, stone, Direction.UP, brush, InteractionHand.MAIN_HAND);
        PaintEntry e = entry(helper, stone);
        helper.assertTrue(e != null && e.glow(), "Block should have glow paint");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void paletteFillsSwitchesAndFeedsBrush(GameTestHelper helper) {
        BlockPos red = new BlockPos(2, 1, 2), blue = new BlockPos(4, 1, 2), stone = new BlockPos(6, 1, 2);
        helper.setBlock(red, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 3, PaintColors.indexOf(DyeColor.RED), false));
        helper.setBlock(blue, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 3, PaintColors.indexOf(DyeColor.BLUE), false));
        helper.setBlock(stone, Blocks.STONE);
        ServerPlayer player = player(helper);
        ItemStack palette = new ItemStack(ModContent.palette.get());

        clickFace(helper, player, red, Direction.UP, palette, InteractionHand.MAIN_HAND);
        clickFace(helper, player, blue, Direction.UP, palette, InteractionHand.MAIN_HAND);
        PaletteContents contents = palette.get(ModContent.paletteContents.get());
        helper.assertTrue(contents.slots().get(0).isPresent() && contents.slots().get(1).isPresent(), "Two slots should be filled");
        helper.assertTrue(contents.selected() == 1, "The last filled slot should be selected");

        player.setShiftKeyDown(true);
        player.gameMode.useItem(player, helper.getLevel(), palette, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        helper.assertTrue(palette.get(ModContent.paletteContents.get()).selected() == 0, "Sneak-use should switch to the next filled slot");

        // Palette in the off hand feeds a dry brush.
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, palette);
        clickFace(helper, player, stone, Direction.UP, new ItemStack(Items.BRUSH), InteractionHand.MAIN_HAND);
        PaintEntry e = entry(helper, stone);
        helper.assertTrue(e != null && e.color() == PaintColors.rgb(PaintColors.indexOf(DyeColor.RED)), "Stone should be painted red from the palette");
        int left = palette.get(ModContent.paletteContents.get()).slots().get(0).orElseThrow().amount();
        helper.assertTrue(left == PaintSettings.paletteStrokesPerSlot - 1, "One stroke should come out of the palette slot");
        helper.succeed();
    }

    @GameTest(template = ROOM, timeoutTicks = 60)
    public static void sprayCanPaintsWhereItLands(GameTestHelper helper) {
        wall(helper, 6, 1, 7, 1, 5);
        ServerPlayer player = player(helper);
        ItemStack can = loaded(ModContent.sprayCan.get(), 10);
        useLookingSouth(helper, player, new BlockPos(4, 1, 2), can);
        helper.assertTrue(can.get(ModContent.paint.get()).amount() == 9, "One shot should be used");
        helper.succeedWhen(() -> {
            boolean any = false;
            for (int x = 1; x <= 7; x++) for (int y = 1; y <= 5; y++) any |= painted(helper, new BlockPos(x, y, 6));
            helper.assertTrue(any, "The paint blob should paint the wall where it lands");
        });
    }

    @GameTest(template = ROOM)
    public static void paletteWinsOverToolPaint(GameTestHelper helper) {
        BlockPos stone = new BlockPos(4, 1, 2);
        helper.setBlock(stone, Blocks.STONE);
        ServerPlayer player = player(helper);
        ItemStack palette = new ItemStack(ModContent.palette.get());
        PaintLoad red = new PaintLoad(PaintColors.rgb(PaintColors.indexOf(DyeColor.RED)), "red", false, 10);
        palette.set(ModContent.paletteContents.get(), PaletteContents.EMPTY.withSlot(0, red));
        player.setItemInHand(InteractionHand.OFF_HAND, palette);
        ItemStack brush = loaded(Items.BRUSH, 50); // blue on the brush itself

        clickFace(helper, player, stone, Direction.UP, brush, InteractionHand.MAIN_HAND);
        helper.assertTrue(entry(helper, stone).color() == red.color(), "The palette's color should win over the brush's own paint");
        helper.assertTrue(brush.get(ModContent.paint.get()).amount() == 50, "The brush's own paint should be untouched");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void bucketFillsPoursAndFeedsTools(GameTestHelper helper) {
        BlockPos cauldron = new BlockPos(2, 1, 2), empty = new BlockPos(4, 1, 2), stone = new BlockPos(6, 1, 2);
        helper.setBlock(cauldron, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 3, PaintColors.indexOf(DyeColor.CYAN), false));
        helper.setBlock(empty, Blocks.CAULDRON);
        helper.setBlock(stone, Blocks.STONE);
        ServerPlayer player = player(helper);
        ItemStack bucket = new ItemStack(ModContent.paintBucket.get());

        for (int i = 0; i < 3; i++) clickFace(helper, player, cauldron, Direction.UP, bucket, InteractionHand.MAIN_HAND);
        helper.assertTrue(bucket.get(ModContent.paint.get()).amount() == 3, "Bucket should hold 3 levels");
        helper.assertBlockPresent(Blocks.CAULDRON, cauldron);

        clickFace(helper, player, empty, Direction.UP, bucket, InteractionHand.MAIN_HAND);
        helper.assertBlockState(empty, st -> st.is(ModContent.paintCauldron.get()) && st.getValue(PaintCauldronBlock.COLOR) == PaintColors.indexOf(DyeColor.CYAN),
                () -> "Pouring into an empty cauldron should make a cyan paint cauldron");
        helper.assertTrue(bucket.get(ModContent.paint.get()).amount() == 2, "Pouring uses one level");

        // A bucket in the off hand is a paint source, like a palette: the brush paints straight from it.
        player.setItemInHand(InteractionHand.OFF_HAND, bucket);
        ItemStack brush = new ItemStack(Items.BRUSH);
        brush.set(ModContent.paint.get(), new com.sketano.prolificpainting.tools.PaintLoad(PaintColors.rgb(PaintColors.indexOf(DyeColor.RED)), "red", false, 10));
        clickFace(helper, player, stone, Direction.UP, brush, InteractionHand.MAIN_HAND);
        helper.assertTrue(painted(helper, stone), "Brush should paint from the off-hand bucket");
        helper.assertTrue(bucket.get(ModContent.paint.get()).amount() == 1, "The first stroke opens one level");
        helper.assertTrue(BucketContents.open(bucket) == com.sketano.prolificpainting.PaintSettings.bucketStrokesPerLevel - 1,
                "One stroke should come out of the opened level");
        helper.assertTrue(brush.get(ModContent.paint.get()).amount() == 10, "The brush's own paint is kept for later");
        helper.assertTrue(com.sketano.prolificpainting.tools.PaintTools.shownPaint(brush, bucket).samePaint(BucketContents.paint(bucket)),
                "The brush shows the bucket's paint");

        // Drawing everything empties the bucket completely; the opened level can't be poured.
        BucketContents.draw(bucket, 2 * com.sketano.prolificpainting.PaintSettings.bucketStrokesPerLevel);
        helper.assertTrue(BucketContents.paint(bucket) == null && !bucket.has(ModContent.bucketOpen.get()), "Bucket should be empty");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void placedBucketDipsAndPicksUp(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 1, 4);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, BucketContents.apply(ModContent.paintBucketBlock.get().defaultBlockState(),
                withBucketPaint(new ItemStack(ModContent.paintBucket.get()), DyeColor.ORANGE, 5)));
        ServerPlayer player = player(helper);
        ItemStack brush = new ItemStack(Items.BRUSH);

        clickFace(helper, player, at, Direction.UP, brush, InteractionHand.MAIN_HAND);
        helper.assertTrue(brush.has(ModContent.paint.get()), "Brush should be dipped in the placed bucket");
        helper.assertBlockProperty(at, PaintBucketBlock.PAINT, 4);

        // Empty hand picks it up, paint and all.
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockPos abs = helper.absolutePos(at);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        helper.assertBlockPresent(Blocks.AIR, at);
        boolean found = false;
        for (ItemStack s : player.getInventory().items) {
            if (s.is(ModContent.paintBucket.get()) && s.has(ModContent.paint.get()) && s.get(ModContent.paint.get()).amount() == 4) found = true;
        }
        helper.assertTrue(found, "Picked-up bucket should still hold 4 levels");
        helper.succeed();
    }

    private static ItemStack withBucketPaint(ItemStack bucket, DyeColor dye, int levels) {
        bucket.set(ModContent.paint.get(), new PaintLoad(PaintColors.rgb(PaintColors.indexOf(dye)), dye.getName(), false, levels));
        return bucket;
    }

    @GameTest(template = ROOM, timeoutTicks = 60)
    public static void paintGunSplotchesAndHurtsMobs(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        // A pig in a box straight ahead of the player, at eye height.
        for (int x = 3; x <= 5; x++) for (int y = 0; y <= 3; y++) helper.setBlock(new BlockPos(x, y, 7), Blocks.STONE);
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(4, 1, 5));
        pig.setNoAi(true);
        float health = pig.getHealth();
        ItemStack gun = loaded(ModContent.paintGun.get(), 20);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        BlockPos abs = helper.absolutePos(new BlockPos(4, 1, 1));
        player.moveTo(abs.getX() + 0.5, abs.getY() - 0.9, abs.getZ() + 0.5, 0.0f, 0.0f); // eyes level with the pig
        HeldTools.setHolding(player, true, InteractionHand.MAIN_HAND);
        HeldTools.setHolding(player, false, InteractionHand.MAIN_HAND);
        // The shot starts the gun's item cooldown (hotbar sweep); pressing again during it doesn't fire.
        helper.assertTrue(player.getCooldowns().isOnCooldown(ModContent.paintGun.get()), "A shot should start the gun's cooldown");
        int left = gun.get(ModContent.paint.get()).amount();
        HeldTools.setHolding(player, true, InteractionHand.MAIN_HAND);
        HeldTools.setHolding(player, false, InteractionHand.MAIN_HAND);
        helper.assertTrue(gun.get(ModContent.paint.get()).amount() == left, "No second shot during the cooldown");
        helper.succeedWhen(() -> {
            helper.assertTrue(!Services.PLATFORM.getSplotches(pig).isEmpty(), "Pig should have a paint splotch");
            helper.assertTrue(Services.PLATFORM.getSplotches(pig).list().get(0).hit() != null, "The splotch should know where the paint hit");
            helper.assertTrue(pig.getHealth() < health, "Pig should take damage from the paint gun");
        });
    }

    private static Pig paintTarget(GameTestHelper helper) {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(4, 1, 6));
        pig.setNoAi(true);
        pig.setYRot(180);
        pig.setYBodyRot(180);
        return pig;
    }

    /** A player at (4, 1, 3) looking at the pig's middle. */
    private static net.minecraft.server.level.ServerPlayer lookingAt(GameTestHelper helper, Pig pig, boolean sneaking) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos stand = helper.absolutePos(new BlockPos(4, 1, 3));
        player.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0, 0);
        net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
        net.minecraft.world.phys.Vec3 to = pig.getBoundingBox().getCenter().subtract(eye);
        float pitch = (float) Math.toDegrees(-Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
        player.moveTo(player.getX(), player.getY(), player.getZ(), 0, pitch);
        player.setShiftKeyDown(sneaking);
        return player;
    }

    private static ItemStack dipped(net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModContent.paint.get(), new com.sketano.prolificpainting.tools.PaintLoad(0xB02E26, "red", false, 10));
        return stack;
    }

    /** A dipped brush aimed at a mob (with no action of its own) paints it where it points. */
    @GameTest(template = ROOM)
    public static void brushPaintsMob(GameTestHelper helper) {
        Pig pig = paintTarget(helper);
        var player = lookingAt(helper, pig, false);
        ItemStack brush = dipped(Items.BRUSH);
        player.setItemInHand(InteractionHand.MAIN_HAND, brush);
        player.gameMode.useItem(player, helper.getLevel(), brush, InteractionHand.MAIN_HAND);
        var list = Services.PLATFORM.getSplotches(pig).list();
        helper.assertTrue(list.size() == 1 && list.get(0).hit() != null && list.get(0).hit().forward() > 0.3f,
                "The brush should leave one splotch on the pig's front, got " + list);
        helper.assertTrue(brush.get(ModContent.paint.get()).amount() == 9, "Painting a mob should use paint");
        helper.succeed();
    }

    /** Sneaking with a brush paints a mob before the mob reacts; a wet sponge scrubs it clean. */
    @GameTest(template = ROOM)
    public static void sneakBrushAndSpongeOnMob(GameTestHelper helper) {
        Pig pig = paintTarget(helper);
        var player = lookingAt(helper, pig, true);
        ItemStack brush = dipped(Items.BRUSH);
        player.setItemInHand(InteractionHand.MAIN_HAND, brush);
        player.interactOn(pig, InteractionHand.MAIN_HAND);
        helper.assertTrue(Services.PLATFORM.hasSplotches(pig), "Sneak + brush should paint the pig");
        ItemStack sponge = new ItemStack(Items.WET_SPONGE);
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, sponge);
        player.gameMode.useItem(player, helper.getLevel(), sponge, InteractionHand.MAIN_HAND);
        helper.assertFalse(Services.PLATFORM.hasSplotches(pig), "A wet sponge should scrub the pig clean");
        helper.succeed();
    }

    /** Past the limit, the oldest paint fades out instead of vanishing. */
    @GameTest(template = ROOM)
    public static void fullMobFadesOldestPaint(GameTestHelper helper) {
        Pig pig = paintTarget(helper);
        int limit = com.sketano.prolificpainting.PaintSettings.maxSplotches;
        for (int i = 0; i <= limit; i++) SplotchManager.splotch(pig, 0x112233 + i, false);
        var list = Services.PLATFORM.getSplotches(pig).list();
        long retiring = list.stream().filter(com.sketano.prolificpainting.splotch.Splotch::retiring).count();
        helper.assertTrue(list.size() == limit + 1 && retiring == 1 && list.get(0).retiring(),
                "One over the limit: all paint still there, the oldest fading; got " + list.size() + " with " + retiring + " fading");
        helper.succeed();
    }

    /** Paint lands where it hits: front and high from the front at head height, back and low from behind. */
    @GameTest(template = ROOM)
    public static void splotchRemembersWhereItHit(GameTestHelper helper) {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(4, 1, 4));
        pig.setNoAi(true);
        pig.setYRot(0);
        pig.setYBodyRot(0); // facing +Z (south)
        net.minecraft.world.phys.Vec3 feet = pig.position();
        float height = pig.getBbHeight();

        net.minecraft.world.phys.Vec3 front = com.sketano.prolificpainting.spray.PaintGlobEntity.hitPoint(
                feet.add(0, height * 0.8, 2), new net.minecraft.world.phys.Vec3(0, 0, -1.5), pig.getBoundingBox());
        SplotchManager.splotch(pig, 0xFF0000, false, front, new net.minecraft.world.phys.Vec3(0, 0, -1.5));
        com.sketano.prolificpainting.splotch.HitSpot spot = Services.PLATFORM.getSplotches(pig).list().get(0).hit();
        helper.assertTrue(spot != null && spot.forward() > 0.4f && spot.up() > 0.7f && Math.abs(spot.side()) < 0.1f,
                "Hit from the front at head height should be high on the front, got " + spot);
        helper.assertTrue(spot.dirForward() < -0.99f, "Paint flying at the pig's face moves backward along its body, got " + spot);

        net.minecraft.world.phys.Vec3 back = com.sketano.prolificpainting.spray.PaintGlobEntity.hitPoint(
                feet.add(0.2, height * 0.2, -2), new net.minecraft.world.phys.Vec3(0, 0, 1.5), pig.getBoundingBox());
        com.sketano.prolificpainting.splotch.HitSpot low = com.sketano.prolificpainting.splotch.HitSpot.of(pig, back, new net.minecraft.world.phys.Vec3(0, 0, 1.5));
        helper.assertTrue(low.forward() < -0.4f && low.up() < 0.3f && low.side() != 0,
                "Hit from behind near the feet should be low on the back, got " + low);

        // Turning the pig turns the spot with it: the front stays the front.
        net.minecraft.world.phys.Vec3 offset = spot.offset(90, pig.getBbWidth(), height);
        helper.assertTrue(offset.x < -0.3 && Math.abs(offset.z) < 0.05, "Spot should turn with the body, got " + offset);
        helper.succeed();
    }

    @GameTest(template = ROOM, timeoutTicks = 300)
    public static void splotchesWashOffInWater(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.WATER);
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(4, 1, 4));
        pig.setNoAi(true);
        SplotchManager.splotch(pig, 0xFF0000, false);
        helper.assertTrue(!Services.PLATFORM.getSplotches(pig).isEmpty(), "Splotch should be added");
        int lifetime = Services.PLATFORM.getSplotches(pig).list().get(0).lifetime();
        // In water it ages ~12x faster: it must be gone well before its dry lifetime.
        helper.runAfterDelay(lifetime / PaintSettings.waterWashMultiplier + 5, () -> {
            helper.assertTrue(Services.PLATFORM.getSplotches(pig).isEmpty(), "Water should wash the splotch off quickly");
            helper.succeed();
        });
    }

    @GameTest(template = ROOM)
    public static void scrubbingSpongeScrubsAndNeverPlaces(GameTestHelper helper) {
        wall(helper, 4, 1, 7, 1, 5);
        BlockPos target = new BlockPos(4, 2, 4), next = new BlockPos(5, 2, 4);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(target), 0x3355FF, false);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(next), 0x3355FF, false);
        ItemStack sponge = new ItemStack(ModContent.scrubbingSponge.get());
        useLookingSouth(helper, player(helper), new BlockPos(4, 1, 1), sponge); // eyes at y≈2.6 → aims at (4,2,4)

        helper.assertFalse(painted(helper, target), "The block under the crosshair should be scrubbed");
        helper.assertTrue(painted(helper, next), "The sponge scrubs one block at a time, not 3x3");
        helper.assertTrue(sponge.getCount() == 1 && sponge.getDamageValue() == 0, "The sponge is never used up");
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, 3)); // nothing placed in front of the wall
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void offHandSpongeLeavesMainHandAlone(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack sponge = new ItemStack(ModContent.scrubbingSponge.get());
        var item = (com.sketano.prolificpainting.sponge.ScrubbingSpongeItem) sponge.getItem();
        player.setItemInHand(InteractionHand.OFF_HAND, sponge);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
        helper.assertFalse(item.canHold(player, InteractionHand.OFF_HAND, sponge), "Off-hand sponge must not take the main hand's clicks");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(item.canHold(player, InteractionHand.OFF_HAND, sponge), "Off-hand sponge works with an empty main hand");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void firstCoatAndGlowUpAdvancements(GameTestHelper helper) {
        BlockPos cauldron = new BlockPos(2, 1, 2), stone = new BlockPos(4, 1, 2);
        helper.setBlock(cauldron, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 3, PaintColors.indexOf(DyeColor.LIME), false));
        helper.setBlock(stone, Blocks.STONE);
        ServerPlayer player = player(helper);
        var advancements = helper.getLevel().getServer().getAdvancements();
        var firstCoat = advancements.get(ProlificPainting.id("first_coat"));
        var glowUp = advancements.get(ProlificPainting.id("glow_up"));
        helper.assertTrue(firstCoat != null && glowUp != null, "Advancements should load");
        helper.assertFalse(player.getAdvancements().getOrStartProgress(firstCoat).isDone(), "Not painted yet");

        clickFace(helper, player, stone, Direction.UP, loaded(Items.BRUSH, 10), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getAdvancements().getOrStartProgress(firstCoat).isDone(), "Painting a block gives First Coat");

        clickFace(helper, player, cauldron, Direction.UP, new ItemStack(Items.GLOW_INK_SAC), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getAdvancements().getOrStartProgress(glowUp).isDone(), "Glow ink in paint gives Glow Up");
        helper.succeed();
    }
}
