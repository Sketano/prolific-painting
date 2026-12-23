package com.sketano.prolificpainting.debug;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.sketano.prolificpainting.painting.PaintManager;
import java.util.Arrays;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

/** Testing command, part of {@link PaintCommand}: /prolificpainting paintface &lt;pos&gt; &lt;face&gt; &lt;dye&gt; [glow] */
final class PaintFaceCommand {
    private static final DynamicCommandExceptionType UNKNOWN_FACE = new DynamicCommandExceptionType(
            name -> Component.translatable("commands.prolificpainting.unknown_face", name));
    private static final SimpleCommandExceptionType UNCHANGED = new SimpleCommandExceptionType(
            Component.translatable("commands.prolificpainting.unchanged_face"));

    private PaintFaceCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("paintface")
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("face", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        Arrays.stream(Direction.values()).map(Direction::getSerializedName), builder))
                                .then(Commands.argument("dye", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(DyeColor.values()).map(DyeColor::getName), builder))
                                        .executes(ctx -> run(ctx, false))
                                        .then(Commands.literal("glow").executes(ctx -> run(ctx, true))))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx, boolean glow) throws CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
        String name = StringArgumentType.getString(ctx, "face");
        Direction face = Direction.byName(name);
        if (face == null) throw UNKNOWN_FACE.create(name);
        DyeColor dye = PaintCommand.dye(StringArgumentType.getString(ctx, "dye"));
        if (!PaintManager.paintFace(ctx.getSource().getLevel(), pos, face, dye.getTextureDiffuseColor(), glow)) throw UNCHANGED.create();
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.prolificpainting.painted_face",
                face.getSerializedName(), pos.toShortString()), true);
        return 1;
    }
}
