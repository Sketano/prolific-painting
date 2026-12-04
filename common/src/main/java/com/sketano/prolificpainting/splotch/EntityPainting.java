package com.sketano.prolificpainting.splotch;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.platform.Services;
import com.sketano.prolificpainting.tools.PaintTools;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Painting mobs and players directly with the brush and roller (paint projectiles have their own
 * path), and scrubbing them with a wet sponge. Paint lands where the crosshair touches the body.
 */
public final class EntityPainting {
    private EntityPainting() {}

    /**
     * The mob or player under the crosshair within reach ({@code extraReach} on top of the normal
     * entity reach), with the exact point the crosshair touches it. Null if none, or a block is in
     * the way.
     */
    @Nullable
    public static EntityHitResult target(Player player, double extraReach) {
        double reach = player.entityInteractionRange() + extraReach;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0f);
        Vec3 end = eye.add(look.scale(reach));
        AABB box = player.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, box,
                e -> e instanceof LivingEntity && !e.isSpectator() && e.isPickable(), reach * reach);
        if (hit == null) return null;
        HitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS && block.getLocation().distanceToSqr(eye) < hit.getLocation().distanceToSqr(eye)) return null;
        return hit;
    }

    /** Players can only be painted where they could be hurt (server PvP setting, teams), like with projectiles. */
    public static boolean mayPaint(Player painter, Entity target) {
        if (!(target instanceof LivingEntity)) return false;
        return !(target instanceof Player other) || painter.canHarmPlayer(other);
    }

    /** One splotch where the painter's crosshair touches the target. Server only. @return true if painted */
    public static boolean paint(Player painter, LivingEntity target, Vec3 at, PaintTools.Source source) {
        if (!(painter.level() instanceof ServerLevel server) || !mayPaint(painter, target)) return false;
        if (!SplotchManager.splotch(target, source.paint().color(), source.paint().glow(), at, painter.getViewVector(1.0f))) return false;
        source.use(1);
        server.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.8f, 1.1f);
        server.sendParticles(PaintInteractions.dust(source.paint().color()), at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0);
        com.sketano.prolificpainting.advancement.PaintAdvancements.painted(painter);
        return true;
    }

    /** Wet sponge or Scrubbing Sponge: scrubs all paint off. Server only. @return true if there was paint */
    public static boolean scrub(Player player, LivingEntity target) {
        if (!(player.level() instanceof ServerLevel server) || !Services.PLATFORM.hasSplotches(target)) return false;
        if (target instanceof Player other && other != player && !player.canHarmPlayer(other)) return false;
        SplotchManager.clear(target);
        server.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SPONGE_ABSORB, SoundSource.PLAYERS, 0.8f, 1.3f);
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE_POP, target.getX(), target.getY(0.5), target.getZ(), 10,
                target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0.02);
        return true;
    }

    /** Wet sponges scrub mobs when the setting that lets them scrub blocks is on. */
    public static boolean spongeScrubs() {
        return PaintSettings.vanillaWetSpongeScrubs && PaintSettings.entityPaintEnabled;
    }
}
