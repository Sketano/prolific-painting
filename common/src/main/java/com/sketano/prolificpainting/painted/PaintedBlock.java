package com.sketano.prolificpainting.painted;

import com.mojang.serialization.Codec;
import com.sketano.prolificpainting.color.PaintColors;
import com.sketano.prolificpainting.painting.Coat;
import com.sketano.prolificpainting.painting.PaintEntry;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Paint carried by a block item ({@code prolificpainting:painted}): placing it paints the block.
 *
 * @param coat the paint. Separate faces are the item's own (see {@link ItemFaces}), not compass directions.
 */
public record PaintedBlock(Coat coat) {
    public static final Codec<PaintedBlock> CODEC = Coat.CODEC.xmap(PaintedBlock::new, PaintedBlock::coat);
    public static final StreamCodec<ByteBuf, PaintedBlock> STREAM_CODEC = Coat.STREAM_CODEC.map(PaintedBlock::new, PaintedBlock::coat);

    /** The whole block in one paint. */
    public PaintedBlock(int color, boolean glow) {
        this(new Coat(color, glow, null));
    }

    /** A placed block's paint, for its item. */
    public static PaintedBlock of(PaintEntry paint, BlockState state) {
        return new PaintedBlock(paint.turned(face -> ItemFaces.toItem(state, face)).coat());
    }

    /** The paint for the block this item was placed as, turned the way the block was placed. */
    public PaintEntry placedAs(BlockState state) {
        return coat.on(state.getBlock()).turned(face -> ItemFaces.toBlock(state, face));
    }

    /** The paint as the item itself shows it. It isn't on a placed block, so it names none. */
    public PaintEntry onItem() {
        return coat.on(Blocks.AIR);
    }

    /** With separate faces, the color that stands for the whole block. */
    public int color() {
        return coat.color();
    }

    public boolean glow() {
        return coat.glow();
    }

    /** "Painted: Lime" or "Painted: Lime (Glowing)", for tooltips. */
    public Component describe() {
        return describe(color(), glow());
    }

    public static Component describe(int color, boolean glow) {
        Component dye = Component.translatable("color.minecraft." + PaintColors.closestDye(color).getName());
        String key = glow ? "tooltip.prolificpainting.painted.glow" : "tooltip.prolificpainting.painted";
        return Component.translatable(key, dye).withStyle(ChatFormatting.GRAY);
    }
}
