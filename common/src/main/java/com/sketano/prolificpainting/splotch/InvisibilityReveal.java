package com.sketano.prolificpainting.splotch;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.platform.Services;
import net.minecraft.world.entity.LivingEntity;

/**
 * Paint gives away invisible mobs and players (Sketano, Dec 4): mobs see a painted invisible
 * entity as if it weren't invisible. The effect itself stays (its body still doesn't show), only
 * mob sight changes. Any paint counts, and it ends when the paint fades or washes off.
 *
 * How: mobs judge how far they can spot an entity by LivingEntity.getVisibilityPercent (used by
 * every sight-based targeting check, TargetingConditions). Invisibility multiplies it by 0.7 times
 * the share of armor worn (at least 0.1), so a bare invisible player is spotted at 7% of the normal
 * range. This undoes exactly that factor and nothing else, so sneaking and wearing a mob's head still
 * count as usual. NeoForge applies it through LivingVisibilityEvent, Fabric through a small Mixin.
 *
 * Runs for every targeting check of every mob, so it returns at once unless the entity is invisible.
 * Server option paintRevealsInvisibleToMobs.
 */
public final class InvisibilityReveal {
    /** Vanilla's invisibility factor in getVisibilityPercent (1.21.1): 0.7 x armor cover, at least 0.1 cover. */
    private static final double VANILLA_INVISIBLE_FACTOR = 0.7;
    private static final float VANILLA_MIN_ARMOR_COVER = 0.1f;

    private InvisibilityReveal() {}

    /** What to multiply this entity's visibility by: 1 unless it's invisible and painted. */
    public static double multiplier(LivingEntity entity) {
        if (!entity.isInvisible() || !PaintSettings.paintRevealsInvisibleToMobs || !Services.PLATFORM.hasSplotches(entity)) return 1.0;
        float cover = Math.max(entity.getArmorCoverPercentage(), VANILLA_MIN_ARMOR_COVER);
        return 1.0 / (VANILLA_INVISIBLE_FACTOR * cover);
    }
}
