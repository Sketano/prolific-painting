package com.sketano.prolificpainting.painted;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sketano.prolificpainting.color.PaintColors;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Paint carried by a block item ({@code prolificpainting:painted}): placing it paints the block.
 * One color for now; pixel painting will grow this into per-pixel paint.
 */
public record PaintedBlock(int color, boolean glow) {
    public static final Codec<PaintedBlock> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("color").forGetter(PaintedBlock::color),
            Codec.BOOL.optionalFieldOf("glow", false).forGetter(PaintedBlock::glow)
    ).apply(i, PaintedBlock::new));

    public static final StreamCodec<ByteBuf, PaintedBlock> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, PaintedBlock::color,
            ByteBufCodecs.BOOL, PaintedBlock::glow,
            PaintedBlock::new);

    public PaintedBlock {
        color &= 0xFFFFFF;
    }

    /** "Painted: Lime" or "Painted: Lime (Glowing)", for tooltips. */
    public Component describe() {
        Component dye = Component.translatable("color.minecraft." + PaintColors.closestDye(color).getName());
        String key = glow ? "tooltip.prolificpainting.painted.glow" : "tooltip.prolificpainting.painted";
        return Component.translatable(key, dye).withStyle(ChatFormatting.GRAY);
    }
}
