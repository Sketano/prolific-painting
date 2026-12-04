package com.sketano.prolificpainting.debug;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.color.PaintColors;
import com.sketano.prolificpainting.painting.PaintManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Builds a test wall in front of the player: every block in the {@code prolificpainting:paint_gallery}
 * tag, unpainted on the bottom row and painted directly above. Blocks with a "lit" state get a
 * second, lit copy. Use it to see how painting looks across many textures at once.
 *
 * The block list is a tag, so pack makers can add their own blocks (it already includes c:ores, so
 * modded ores show up automatically). Overwrites blocks where it builds: test worlds only.
 */
public final class PaintGallery {
    public static final TagKey<Block> GALLERY = TagKey.create(Registries.BLOCK, ProlificPainting.id("paint_gallery"));
    private static final int COLUMNS = 16;
    private static final int ROW_HEIGHT = 3;   // plain, painted, gap
    private static final int MAX_ENTRIES = 256;
    /** Flag 2 = tell clients, but don't update neighbours: lamps stay lit, sand doesn't fall. */
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS;

    private PaintGallery() {}

    public static int build(CommandSourceStack source, DyeColor dye) {
        ServerLevel level = source.getLevel();
        List<BlockState> states = new ArrayList<>();
        for (Holder<Block> holder : BuiltInRegistries.BLOCK.getTagOrEmpty(GALLERY)) {
            BlockState state = holder.value().defaultBlockState();
            states.add(state);
            if (state.hasProperty(BlockStateProperties.LIT) && !state.getValue(BlockStateProperties.LIT)) {
                states.add(state.setValue(BlockStateProperties.LIT, true));
            }
            if (states.size() >= MAX_ENTRIES) break;
        }
        if (states.isEmpty()) {
            source.sendFailure(Component.translatable("commands.prolificpainting.gallery.empty"));
            return 0;
        }

        BlockPos origin = BlockPos.containing(source.getPosition()).offset(-COLUMNS / 2, 0, 3);
        int color = PaintColors.rgb(PaintColors.indexOf(dye));
        for (int i = 0; i < states.size(); i++) {
            BlockPos plain = origin.offset(i % COLUMNS, (i / COLUMNS) * ROW_HEIGHT, 0);
            BlockPos painted = plain.above();
            if (!level.isLoaded(plain) || !level.isLoaded(painted)) continue;
            level.setBlock(plain, states.get(i), PLACE_FLAGS);
            level.setBlock(painted, states.get(i), PLACE_FLAGS);
            PaintManager.paint(level, painted, color);
        }
        int count = states.size();
        source.sendSuccess(() -> Component.translatable("commands.prolificpainting.gallery.built", count), true);
        return count;
    }
}
