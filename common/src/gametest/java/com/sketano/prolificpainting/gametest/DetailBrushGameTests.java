package com.sketano.prolificpainting.gametest;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.cauldron.PaintCauldronBlock;
import com.sketano.prolificpainting.color.PaintColors;
import com.sketano.prolificpainting.painted.PaintedBlock;
import com.sketano.prolificpainting.painting.Coat;
import com.sketano.prolificpainting.painting.FacePaints;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.palette.PaletteContents;
import com.sketano.prolificpainting.platform.Services;
import com.sketano.prolificpainting.tools.PaintLoad;
import com.sketano.prolificpainting.tools.held.HeldTools;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The Detail Brush, and scrubbing single faces with both sponges, through real clicks. */
public final class DetailBrushGameTests {
    private static final String EMPTY = "empty", ROOM = "empty_large";
    private static final BlockPos A = new BlockPos(1, 1, 1);
    private static final int RED = 0xB02E26, BLUE = 0x3C44AA;

    private DetailBrushGameTests() {}

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(1.5, 1, 0.5)));
        return player;
    }

    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos relative, Direction face, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos pos = helper.absolutePos(relative);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    private static ItemStack dipped(int color, int amount) {
        ItemStack brush = new ItemStack(ModContent.detailBrush.get());
        brush.set(ModContent.paint.get(), new PaintLoad(color, "red", false, amount));
        return brush;
    }

    private static int left(ItemStack brush) {
        PaintLoad paint = brush.get(ModContent.paint.get());
        return paint == null ? 0 : paint.amount();
    }

    private static PaintEntry paint(GameTestHelper helper, BlockPos relative) {
        return PaintManager.get(helper.getLevel(), helper.absolutePos(relative));
    }

    private static FacePaints.Face plain(int color) {
        return new FacePaints.Face(color, false);
    }

    @GameTest(template = EMPTY)
    public static void dipsAndPaintsOneFace(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack brush = new ItemStack(ModContent.detailBrush.get());
        helper.setBlock(A, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 3, PaintColors.indexOf(DyeColor.RED), true));
        click(helper, player, A, Direction.UP, brush);
        helper.assertBlockProperty(A, LayeredCauldronBlock.LEVEL, 2);
        helper.assertValueEqual(left(brush), PaintSettings.detailBrushStrokesPerDip, "strokes after a dip");
        player.getCooldowns().removeCooldown(brush.getItem()); // skip the after-dip cooldown

        helper.setBlock(A, Blocks.STONE);
        click(helper, player, A, Direction.NORTH, brush);
        FacePaints.Face red = new FacePaints.Face(PaintColors.rgb(PaintColors.indexOf(DyeColor.RED)), true);
        helper.assertValueEqual(paint(helper, A), PaintEntry.ofFaces(FacePaints.NONE.with(Direction.NORTH, red), Blocks.STONE), "paint after one click");
        helper.assertValueEqual(left(brush), PaintSettings.detailBrushStrokesPerDip - 1, "strokes after one face");
        click(helper, player, A, Direction.NORTH, brush);
        helper.assertValueEqual(left(brush), PaintSettings.detailBrushStrokesPerDip - 1, "strokes after the same face again");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void changesOneFaceOfAPaintedBlock(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        PaintManager.paint(helper.getLevel(), helper.absolutePos(A), RED);
        ItemStack brush = dipped(BLUE, 1);
        click(helper, player(helper), A, Direction.EAST, brush);
        for (Direction face : Direction.values()) {
            helper.assertValueEqual(paint(helper, A).color(face), face == Direction.EAST ? BLUE : RED, "color of the " + face + " face");
        }
        helper.assertFalse(brush.has(ModContent.paint.get()), "The last stroke should empty the brush");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void paintsFromAPaletteInTheOtherHand(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        ServerPlayer player = player(helper);
        ItemStack palette = new ItemStack(ModContent.palette.get()), brush = dipped(RED, 5);
        palette.set(ModContent.paletteContents.get(), PaletteContents.EMPTY.withSlot(0, new PaintLoad(BLUE, "blue", false, 8)));
        player.setItemInHand(InteractionHand.OFF_HAND, palette);
        click(helper, player, A, Direction.UP, brush);
        helper.assertValueEqual(paint(helper, A).color(Direction.UP), BLUE, "color from the palette");
        helper.assertValueEqual(palette.get(ModContent.paletteContents.get()).selectedPaint().amount(), 7, "paint left on the palette");
        helper.assertValueEqual(left(brush), 5, "paint left on the brush itself");
        helper.succeed();
    }

    /** Turned off, or without paint, it's an item that does nothing. */
    @GameTest(template = EMPTY)
    public static void doesNothingWhenOffOrDry(GameTestHelper helper) {
        helper.setBlock(A, Blocks.STONE);
        ServerPlayer player = player(helper);
        click(helper, player, A, Direction.UP, new ItemStack(ModContent.detailBrush.get()));
        helper.assertTrue(paint(helper, A) == null, "A dry brush shouldn't paint");
        PaintSettings.detailBrushEnabled = false;
        try {
            click(helper, player, A, Direction.UP, dipped(RED, 5));
        } finally {
            PaintSettings.detailBrushEnabled = true;
        }
        helper.assertTrue(paint(helper, A) == null, "A brush that's turned off shouldn't paint");
        helper.succeed();
    }

    /** Decided Dec 23: mobs are for the regular brush. */
    @GameTest(template = ROOM)
    public static void leavesMobsAlone(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4));
        ServerPlayer player = player(helper);
        ItemStack brush = dipped(RED, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, brush);
        player.moveTo(pig.getX(), pig.getY(), pig.getZ() - 2, 0, 20);
        for (boolean sneak : new boolean[]{false, true}) {
            player.setShiftKeyDown(sneak);
            player.connection.handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket
                    .createInteractionPacket(pig, sneak, InteractionHand.MAIN_HAND));
            player.gameMode.useItem(player, helper.getLevel(), brush, InteractionHand.MAIN_HAND);
        }
        helper.assertFalse(Services.PLATFORM.hasSplotches(pig), "The pig should stay clean");
        helper.assertValueEqual(left(brush), 5, "paint left on the brush");
        helper.succeed();
    }

    @GameTest(template = ROOM)
    public static void spongesScrubTheFacePointedAt(GameTestHelper helper) {
        BlockPos block = new BlockPos(4, 2, 4), pos = helper.absolutePos(block);
        ServerPlayer player = player(helper);
        FacePaints faces = FacePaints.NONE.with(Direction.NORTH, plain(RED)).with(Direction.UP, plain(BLUE));
        PaintEntry onlyTop = PaintEntry.ofFaces(FacePaints.NONE.with(Direction.UP, plain(BLUE)), Blocks.STONE);

        // Vanilla's wet sponge.
        helper.setBlock(block, Blocks.STONE);
        PaintManager.place(helper.getLevel(), pos, PaintEntry.ofFaces(faces, Blocks.STONE));
        ItemStack sponge = new ItemStack(Items.WET_SPONGE);
        click(helper, player, block, Direction.NORTH, sponge);
        helper.assertValueEqual(paint(helper, block), onlyTop, "paint after the wet sponge");
        click(helper, player, block, Direction.NORTH, sponge); // bare now, but the block still has paint
        helper.assertBlockPresent(Blocks.AIR, block.north());
        helper.assertValueEqual(paint(helper, block), onlyTop, "paint after scrubbing a bare face");

        // The Scrubbing Sponge, held while looking south at the north face.
        PaintManager.place(helper.getLevel(), pos, PaintEntry.ofFaces(faces, Blocks.STONE));
        BlockPos stand = helper.absolutePos(new BlockPos(4, 1, 2));
        player.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModContent.scrubbingSponge.get()));
        HeldTools.setHolding(player, true, InteractionHand.MAIN_HAND);
        HeldTools.setHolding(player, false, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(paint(helper, block), onlyTop, "paint after the Scrubbing Sponge");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void hasARecipe(GameTestHelper helper) {
        CraftingInput input = CraftingInput.of(1, 3, List.of(new ItemStack(Items.FEATHER), new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.STICK)));
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent() && recipe.get().id().equals(ProlificPainting.id("detail_brush")), "The recipe should make a Detail Brush, got " + recipe);
        helper.assertTrue(helper.getLevel().getServer().getAdvancements().get(ProlificPainting.id("recipes/tools/detail_brush")) != null, "The recipe book unlock should load");
        helper.succeed();
    }

    /** A block item painted by face names each of its paints once. */
    @GameTest(template = EMPTY)
    public static void tooltipNamesEveryPaint(GameTestHelper helper) {
        FacePaints faces = FacePaints.NONE.with(Direction.UP, plain(RED)).with(Direction.NORTH, plain(RED)).with(Direction.EAST, new FacePaints.Face(BLUE, true));
        Component line = new PaintedBlock(new Coat(0, false, faces)).describe();
        TranslatableContents contents = (TranslatableContents) line.getContents();
        helper.assertValueEqual(contents.getKey(), "tooltip.prolificpainting.painted.faces", "tooltip line");
        String list = contents.getArgs()[0].toString();
        helper.assertTrue(list.split("color.minecraft.red", -1).length == 2 && list.contains("color.minecraft.blue") && list.contains("glowing"),
                "Each paint should be named once, glow in words, got " + list);
        helper.succeed();
    }
}
