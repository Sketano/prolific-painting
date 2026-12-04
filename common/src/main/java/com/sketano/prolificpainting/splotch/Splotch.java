package com.sketano.prolificpainting.splotch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

/**
 * One paint splotch on an entity.
 *
 * @param color    0xRRGGBB
 * @param glow     glow paint (drawn at full brightness)
 * @param variant  blob shape, unique per entity (and, without a hit point, its fixed spot on the skin)
 * @param age      ticks it has existed (counts faster in rain and water)
 * @param lifetime ticks until it's completely gone (set when it lands, from the server config)
 * @param fade     ticks it takes to fade out at the end of its life (0 = the last quarter of its life)
 * @param hit      where the paint hit the body, or null (older splotches, or paint without a hit
 *                 point): then the variant's fixed spot on the skin is used
 */
public record Splotch(int color, boolean glow, int variant, int age, int lifetime, int fade, @Nullable HitSpot hit) {
    public Splotch(int color, boolean glow, int variant, int age, int lifetime, @Nullable HitSpot hit) {
        this(color, glow, variant, age, lifetime, 0, hit);
    }

    public static final Codec<Splotch> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("color").forGetter(Splotch::color),
            Codec.BOOL.optionalFieldOf("glow", false).forGetter(Splotch::glow),
            Codec.INT.fieldOf("variant").forGetter(Splotch::variant),
            Codec.INT.fieldOf("age").forGetter(Splotch::age),
            Codec.INT.fieldOf("lifetime").forGetter(Splotch::lifetime),
            Codec.INT.optionalFieldOf("fade", 0).forGetter(Splotch::fade),
            HitSpot.CODEC.optionalFieldOf("hit").forGetter(s -> java.util.Optional.ofNullable(s.hit()))
    ).apply(i, (color, glow, variant, age, lifetime, fade, hit) -> new Splotch(color, glow, variant, age, lifetime, fade, hit.orElse(null))));

    public static final StreamCodec<ByteBuf, Splotch> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeInt(s.color);
                buf.writeBoolean(s.glow);
                net.minecraft.network.VarInt.write(buf, s.variant);
                net.minecraft.network.VarInt.write(buf, s.age);
                net.minecraft.network.VarInt.write(buf, s.lifetime);
                net.minecraft.network.VarInt.write(buf, s.fade);
                buf.writeBoolean(s.hit != null);
                if (s.hit != null) HitSpot.STREAM_CODEC.encode(buf, s.hit);
            },
            buf -> new Splotch(buf.readInt(), buf.readBoolean(), net.minecraft.network.VarInt.read(buf), net.minecraft.network.VarInt.read(buf),
                    net.minecraft.network.VarInt.read(buf), net.minecraft.network.VarInt.read(buf), buf.readBoolean() ? HitSpot.STREAM_CODEC.decode(buf) : null));

    /** How many blob shapes / fixed spots each mob skin has. Also the most splotches one mob can carry. */
    public static final int VARIANTS = 64;

    public Splotch aged(int ticks) {
        return new Splotch(color, glow, variant, age + ticks, lifetime, fade, hit);
    }

    /** Fades out over the next {@code ticks} ticks (making room for new paint). */
    public Splotch retire(int ticks) {
        return new Splotch(color, glow, variant, age, Math.min(lifetime, age + ticks), ticks, hit);
    }

    /** Already on its way out because new paint needed room. */
    public boolean retiring() {
        return fade > 0;
    }

    public boolean expired() {
        return age >= lifetime;
    }

    /** 1 while fresh, fading to 0 at the end of its life (the last quarter, or {@code fade} ticks). */
    public float opacity() {
        float fadeStart = fade > 0 ? lifetime - fade : lifetime * 0.75f;
        if (age <= fadeStart) return 1f;
        return Math.max(0f, 1f - (age - fadeStart) / (lifetime - fadeStart));
    }
}
