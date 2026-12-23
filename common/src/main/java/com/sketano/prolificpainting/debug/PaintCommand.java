package com.sketano.prolificpainting.debug;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.PaintManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Testing commands (operators only):
 *   /prolificpainting paint <from> <to> <dye> [glow]
 *   /prolificpainting paintface <pos> <face> <dye> [glow]
 *   /prolificpainting scrub <from> <to>
 *   /prolificpainting gallery <dye>   builds a test wall, see {@link PaintGallery}
 * Dye names come from vanilla's dye list, so Dye Depot's colors work too.
 */
public final class PaintCommand {
    /** Keeps a typo from freezing the server by painting millions of blocks. */
    private static final int MAX_BLOCKS = 32 * 32 * 32;

    private static final DynamicCommandExceptionType TOO_BIG = new DynamicCommandExceptionType(
            max -> Component.translatable("commands.prolificpainting.too_big", max));
    private static final DynamicCommandExceptionType UNKNOWN_DYE = new DynamicCommandExceptionType(
            name -> Component.translatable("commands.prolificpainting.unknown_dye", name));

    private PaintCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(ProlificPainting.MOD_ID)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("paint")
                        .then(Commands.argument("from", BlockPosArgument.blockPos())
                                .then(Commands.argument("to", BlockPosArgument.blockPos())
                                        .then(Commands.argument("dye", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        java.util.Arrays.stream(DyeColor.values()).map(DyeColor::getName), builder))
                                                .executes(ctx -> run(ctx, dye(StringArgumentType.getString(ctx, "dye")), false))
                                                .then(Commands.literal("glow")
                                                        .executes(ctx -> run(ctx, dye(StringArgumentType.getString(ctx, "dye")), true)))))))
                .then(PaintFaceCommand.build())
                .then(Commands.literal("dbg").then(Commands.argument("p", BlockPosArgument.blockPos()).executes(ctx -> {
                    BlockPos p = BlockPosArgument.getBlockPos(ctx, "p"); ServerLevel l = ctx.getSource().getLevel();
                    String raw = l.isLoaded(p) ? String.valueOf(java.util.Optional.ofNullable(com.sketano.prolificpainting.platform.Services.PLATFORM.findPaintData(l.getChunkAt(p))).map(d -> d.get(p)).orElse(null)) : "unloaded";
                    ctx.getSource().sendSuccess(() -> Component.literal("DBG " + p + " block=" + (l.isLoaded(p) ? l.getBlockState(p) : "?") + " raw=" + raw + " get=" + PaintManager.get(l, p)), false);
                    return 1; })))
                .then(Commands.literal("gallery")
                        .then(Commands.argument("dye", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(DyeColor.values()).map(DyeColor::getName), builder))
                                .executes(ctx -> PaintGallery.build(ctx.getSource(), dye(StringArgumentType.getString(ctx, "dye"))))))
                .then(Commands.literal("scrub")
                        .then(Commands.argument("from", BlockPosArgument.blockPos())
                                .then(Commands.argument("to", BlockPosArgument.blockPos())
                                        .executes(ctx -> run(ctx, null, false))))));
    }

    static DyeColor dye(String name) throws CommandSyntaxException {
        DyeColor dye = DyeColor.byName(name, null);
        if (dye == null) throw UNKNOWN_DYE.create(name);
        return dye;
    }

    /** @param dye null = scrub */
    private static int run(CommandContext<CommandSourceStack> ctx, DyeColor dye, boolean glow) throws CommandSyntaxException {
        ServerLevel level = ctx.getSource().getLevel();
        BoundingBox box = BoundingBox.fromCorners(
                BlockPosArgument.getLoadedBlockPos(ctx, "from"), BlockPosArgument.getLoadedBlockPos(ctx, "to"));
        if (box.getXSpan() * box.getYSpan() * box.getZSpan() > MAX_BLOCKS) throw TOO_BIG.create(MAX_BLOCKS);

        int changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            boolean did = dye == null
                    ? PaintManager.clear(level, pos)
                    : PaintManager.paint(level, pos, dye.getTextureDiffuseColor() & 0xFFFFFF, glow);
            if (did) changed++;
        }
        int count = changed;
        ctx.getSource().sendSuccess(() -> Component.translatable(
                dye == null ? "commands.prolificpainting.scrubbed" : "commands.prolificpainting.painted", count), true);
        return count;
    }
}
