package com.sketano.prolificpainting.splotch;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.network.EntitySplotchesPayload;
import com.sketano.prolificpainting.platform.Services;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Server side of paint splotches on mobs and players. Paint on entities never lasts: every splotch
 * ages and disappears, faster in rain and much faster in water. Only entities that actually have
 * splotches are ticked, so the cost is zero when nobody's been painted.
 */
public final class SplotchManager {
    /** Entities with at least one splotch. Weak so unloaded entities don't leak. */
    private static final Set<LivingEntity> SPLOTCHED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final int TICKS_PER_SECOND = 20;

    private SplotchManager() {}

    /**
     * Each variant is a fixed spot on the mob's skin, so a new hit prefers a spot the mob doesn't
     * have paint on yet (otherwise repeated hits would pile onto the same spot).
     */
    private static int pickVariant(LivingEntity entity, List<Splotch> list) {
        long used = 0;
        for (Splotch s : list) used |= 1L << Math.floorMod(s.variant(), Splotch.VARIANTS);
        int free = Splotch.VARIANTS - Long.bitCount(used);
        if (free == 0) return entity.getRandom().nextInt(Splotch.VARIANTS);
        int pick = entity.getRandom().nextInt(free);
        for (int v = 0; v < Splotch.VARIANTS; v++) {
            if ((used & (1L << v)) == 0 && pick-- == 0) return v;
        }
        return 0;
    }

    /** How long paint pushed out by newer paint takes to fade (instead of vanishing). */
    private static final int RETIRE_TICKS = 30;

    /**
     * Makes room for one more splotch: the oldest paint that isn't already leaving fades out
     * quickly. Paint already fading still counts until it's gone; at the hard limit (every spot
     * taken) the oldest is removed at once.
     */
    private static void makeRoom(List<Splotch> list) {
        int active = 0;
        for (Splotch s : list) if (!s.retiring()) active++;
        if (active >= PaintSettings.maxSplotches) {
            for (int i = 0; i < list.size(); i++) {
                if (!list.get(i).retiring()) {
                    list.set(i, list.get(i).retire(RETIRE_TICKS));
                    break;
                }
            }
        }
        while (list.size() >= Splotch.VARIANTS) list.remove(0);
    }

    /** Adds a splotch at a random free spot. @return true if it was added */
    public static boolean splotch(LivingEntity entity, int color, boolean glow) {
        return splotch(entity, color, glow, null, Vec3.ZERO);
    }

    /**
     * Adds a splotch where paint hit ({@code hitPoint} in world coordinates, or null for a random
     * spot; {@code motion} is how the paint was flying). @return true if it was added
     */
    public static boolean splotch(LivingEntity entity, int color, boolean glow, @Nullable Vec3 hitPoint, Vec3 motion) {
        if (!PaintSettings.entityPaintEnabled) return false;
        if (entity instanceof Player && !PaintSettings.paintPlayers) return false;
        EntitySplotches data = Services.PLATFORM.getSplotches(entity);
        List<Splotch> list = data.list();
        makeRoom(list);
        int variant = pickVariant(entity, list);
        list.removeIf(old -> old.variant() == variant); // same spot: the new paint covers the old
        HitSpot hit = hitPoint == null ? null : HitSpot.of(entity, hitPoint, motion);
        list.add(new Splotch(color & 0xFFFFFF, glow, variant, 0, PaintSettings.splotchSeconds * TICKS_PER_SECOND, hit));
        SPLOTCHED.add(entity);
        sync(entity, list);
        return true;
    }

    /** Removes all paint from an entity (e.g. later: a wet sponge on a mob). */
    public static void clear(LivingEntity entity) {
        if (!Services.PLATFORM.hasSplotches(entity)) return;
        EntitySplotches data = Services.PLATFORM.getSplotches(entity);
        data.list().clear();
        sync(entity, data.list());
        Services.PLATFORM.removeSplotches(entity); // nothing left: the entity saves no splotch record
    }

    /** Once per server tick: age splotches, drop the expired ones. */
    public static void tick() {
        if (SPLOTCHED.isEmpty()) return;
        Iterator<LivingEntity> it = SPLOTCHED.iterator();
        while (it.hasNext()) {
            LivingEntity entity = it.next();
            if (entity.isRemoved()) {
                it.remove();
                continue;
            }
            List<Splotch> list = Services.PLATFORM.getSplotches(entity).list();
            int speed = entity.isInWater() ? PaintSettings.waterWashMultiplier
                    : entity.isInWaterOrRain() ? PaintSettings.rainWashMultiplier : 1;
            boolean removed = false;
            for (int i = list.size() - 1; i >= 0; i--) {
                Splotch aged = list.get(i).aged(speed);
                if (aged.expired()) {
                    list.remove(i);
                    removed = true;
                } else {
                    list.set(i, aged);
                }
            }
            // Clients age splotches on their own; we only resync when one disappears or washing speeds things up.
            if (removed || speed > 1 && entity.tickCount % TICKS_PER_SECOND == 0) sync(entity, list);
            if (list.isEmpty()) {
                it.remove();
                Services.PLATFORM.removeSplotches(entity);
            }
        }
    }

    /** Entity loaded from disk with splotches: start ticking it again. */
    public static void onEntityLoaded(LivingEntity entity) {
        if (Services.PLATFORM.hasSplotches(entity)) SPLOTCHED.add(entity);
    }

    /** A player started seeing this entity: send its splotches. */
    public static void onStartTracking(ServerPlayer player, LivingEntity entity) {
        if (!Services.PLATFORM.hasSplotches(entity)) return;
        List<Splotch> list = Services.PLATFORM.getSplotches(entity).list();
        if (!list.isEmpty()) Services.PLATFORM.sendToPlayer(player, new EntitySplotchesPayload(entity.getId(), List.copyOf(list)));
    }

    private static void sync(LivingEntity entity, List<Splotch> list) {
        Services.PLATFORM.sendToPlayersTrackingEntityAndSelf(entity, new EntitySplotchesPayload(entity.getId(), List.copyOf(list)));
    }
}
