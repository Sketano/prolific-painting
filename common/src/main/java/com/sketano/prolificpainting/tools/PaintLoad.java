package com.sketano.prolificpainting.tools;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

/**
 * A load of paint: what's on a brush, roller or spray can, or in one palette slot. The one shared
 * format for everything that carries paint, so later containers (paint bucket, paint gun) plug in
 * without new formats.
 *
 * @param color   0xRRGGBB
 * @param dyeName dye name for tooltips ("red", "maroon"...), kept as text so it stays readable
 *                even if the dye's mod is removed later
 * @param glow    glow paint
 * @param amount  blocks (or shots) left
 */
public record PaintLoad(int color, String dyeName, boolean glow, int amount) {
    public static final Codec<PaintLoad> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("color").forGetter(PaintLoad::color),
            Codec.STRING.fieldOf("dye").forGetter(PaintLoad::dyeName),
            Codec.BOOL.optionalFieldOf("glow", false).forGetter(PaintLoad::glow),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("amount").forGetter(PaintLoad::amount)
    ).apply(i, PaintLoad::new));

    public static final StreamCodec<ByteBuf, PaintLoad> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, PaintLoad::color,
            ByteBufCodecs.STRING_UTF8, PaintLoad::dyeName,
            ByteBufCodecs.BOOL, PaintLoad::glow,
            ByteBufCodecs.VAR_INT, PaintLoad::amount,
            PaintLoad::new);

    public PaintLoad withAmount(int newAmount) {
        return new PaintLoad(color, dyeName, glow, newAmount);
    }

    /** Same paint (color and glow), ignoring how much there is. */
    public boolean samePaint(PaintLoad other) {
        return other != null && color == other.color && glow == other.glow;
    }
}
