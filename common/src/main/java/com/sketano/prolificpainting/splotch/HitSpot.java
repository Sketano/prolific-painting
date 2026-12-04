package com.sketano.prolificpainting.splotch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Where paint hit a mob and which way it was flying, relative to the mob's body so it moves and
 * turns with it. Clients trace the paint's path into the model to find the face it landed on
 * (models often stick out past the hitbox, so the hitbox point alone isn't enough).
 *
 * <p>The point is measured from the feet along the body's facing and divided by the hitbox size,
 * so a mob that grows (a baby) keeps the spot in the same place on its body. The direction is a
 * unit vector in the same body frame.
 *
 * @param side     sideways, in hitbox widths (0 = middle)
 * @param up       height above the feet, in hitbox heights (0 = feet, 1 = top)
 * @param forward  along the body's facing, in hitbox widths (positive = front)
 * @param dirSide  flight direction, sideways part
 * @param dirUp    flight direction, up part
 * @param dirForward flight direction, forward part
 */
public record HitSpot(float side, float up, float forward, float dirSide, float dirUp, float dirForward) {
    public static final Codec<HitSpot> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.fieldOf("side").forGetter(HitSpot::side),
            Codec.FLOAT.fieldOf("up").forGetter(HitSpot::up),
            Codec.FLOAT.fieldOf("forward").forGetter(HitSpot::forward),
            Codec.FLOAT.optionalFieldOf("dir_side", 0f).forGetter(HitSpot::dirSide),
            Codec.FLOAT.optionalFieldOf("dir_up", 0f).forGetter(HitSpot::dirUp),
            Codec.FLOAT.optionalFieldOf("dir_forward", 0f).forGetter(HitSpot::dirForward)
    ).apply(i, HitSpot::new));

    public static final StreamCodec<ByteBuf, HitSpot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeFloat(s.side);
                buf.writeFloat(s.up);
                buf.writeFloat(s.forward);
                buf.writeFloat(s.dirSide);
                buf.writeFloat(s.dirUp);
                buf.writeFloat(s.dirForward);
            },
            buf -> new HitSpot(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));

    /** The spot for a world position and flight direction on this entity, using its current body rotation. */
    public static HitSpot of(LivingEntity entity, Vec3 point, Vec3 motion) {
        Vec3 offset = point.subtract(entity.position());
        float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw); // facing
        double sx = Mth.cos(yaw), sz = Mth.sin(yaw);  // sideways
        float width = Math.max(0.01f, entity.getBbWidth()), height = Math.max(0.01f, entity.getBbHeight());
        Vec3 dir = motion.lengthSqr() > 1e-8 ? motion.normalize() : Vec3.ZERO;
        return new HitSpot(
                (float) (offset.x * sx + offset.z * sz) / width,
                (float) offset.y / height,
                (float) (offset.x * fx + offset.z * fz) / width,
                (float) (dir.x * sx + dir.z * sz),
                (float) dir.y,
                (float) (dir.x * fx + dir.z * fz));
    }

    /** Back to an offset from the entity's feet, for a body rotation (degrees) and hitbox size. */
    public Vec3 offset(float bodyYawDegrees, float width, float height) {
        return rotate(bodyYawDegrees, side * width, up * height, forward * width);
    }

    /** The flight direction in world space for a body rotation (degrees); zero if unknown. */
    public Vec3 direction(float bodyYawDegrees) {
        return rotate(bodyYawDegrees, dirSide, dirUp, dirForward);
    }

    private static Vec3 rotate(float bodyYawDegrees, double s, double u, double f) {
        float yaw = bodyYawDegrees * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        double sx = Mth.cos(yaw), sz = Mth.sin(yaw);
        return new Vec3(s * sx + f * fx, u, s * sz + f * fz);
    }
}
