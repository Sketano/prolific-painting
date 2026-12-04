package com.sketano.prolificpainting.spray;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.splotch.SplotchManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A blob of paint fired by the spray can or paint gun. Paints the block it hits, or leaves a
 * splotch on a mob or player (and does a little damage when fired by the paint gun). Has no model:
 * it's drawn only as a trail of paint-colored particles (client side, no extra packets).
 *
 * Only paints where its owner could build (spawn protection, adventure mode), so it can't grief
 * protected areas from range.
 */
public class PaintGlobEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(PaintGlobEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GLOW = SynchedEntityData.defineId(PaintGlobEntity.class, EntityDataSerializers.BOOLEAN);

    public PaintGlobEntity(EntityType<? extends PaintGlobEntity> type, Level level) {
        super(type, level);
    }

    /** Damage on hit (0 = harmless, like the spray can). Server only, not synced. */
    private float damage;

    public PaintGlobEntity(Level level, LivingEntity owner, int color, boolean glow, float damage) {
        super(ModContent.paintGlob.get(), owner, level);
        entityData.set(COLOR, color);
        entityData.set(GLOW, glow);
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(COLOR, 0xFFFFFF);
        builder.define(GLOW, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() && !isRemoved()) {
            level().addParticle(PaintInteractions.dust(entityData.get(COLOR)), getX(), getY(), getZ(), 0, 0, 0);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (level() instanceof ServerLevel server) {
            if (getOwner() instanceof Player player && PaintInteractions.canEdit(player, server, hit.getBlockPos())) {
                if (PaintManager.paint(server, hit.getBlockPos(), entityData.get(COLOR), entityData.get(GLOW))) {
                    com.sketano.prolificpainting.advancement.PaintAdvancements.painted(player);
                }
            }
            splat(server);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level() instanceof ServerLevel server) {
            // Claim mods can already cancel the hit (NeoForge's projectile impact event). Players
            // can only be painted where they could be hurt (server PvP setting, teams).
            boolean allowed = !(hit.getEntity() instanceof Player targetPlayer)
                    || !(getOwner() instanceof Player owner) || owner.canHarmPlayer(targetPlayer);
            if (allowed && hit.getEntity() instanceof LivingEntity target) {
                if (SplotchManager.splotch(target, entityData.get(COLOR), entityData.get(GLOW),
                        hitPoint(position(), getDeltaMovement(), target.getBoundingBox()), getDeltaMovement())
                        && getOwner() instanceof Player shooter) {
                    com.sketano.prolificpainting.advancement.PaintAdvancements.painted(shooter);
                }
                // Normal damage rules apply, including the short invulnerability after each hit.
                if (damage > 0) target.hurt(damageSources().thrown(this, getOwner()), damage);
            }
            splat(server);
        }
    }

    /** How far around the hitbox a glob still counts as touching it (vanilla projectiles use 0.3). */
    private static final double HIT_MARGIN = 0.3;

    /**
     * Where a glob moving from {@code from} by {@code motion} struck the box. Vanilla only reports
     * which entity was hit (at its feet), so we trace the glob's path against the hitbox ourselves:
     * the first point where the path enters the box, else the point of the box closest to the glob.
     */
    public static Vec3 hitPoint(Vec3 from, Vec3 motion, AABB box) {
        Vec3 start = from.subtract(motion); // a step back, in case the glob is already touching
        Vec3 end = from.add(motion).add(motion);
        Vec3 entry = box.inflate(HIT_MARGIN).clip(start, end).orElse(from);
        return new Vec3(
                Mth.clamp(entry.x, box.minX, box.maxX),
                Mth.clamp(entry.y, box.minY, box.maxY),
                Mth.clamp(entry.z, box.minZ, box.maxZ));
    }

    private void splat(ServerLevel server) {
        server.sendParticles(PaintInteractions.dust(entityData.get(COLOR)), getX(), getY(), getZ(), 8, 0.15, 0.15, 0.15, 0);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.5f, 1.4f);
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("color", entityData.get(COLOR));
        tag.putBoolean("glow", entityData.get(GLOW));
        tag.putFloat("damage", damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(COLOR, tag.getInt("color"));
        entityData.set(GLOW, tag.getBoolean("glow"));
        damage = tag.getFloat("damage");
    }
}
