package com.sketano.prolificpainting.gametest;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.splotch.SplotchManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;

/**
 * Paint gives away invisible mobs and players (InvisibilityReveal): mobs judge how far they can see
 * an entity by getVisibilityPercent, which this checks directly. Shared by both loaders, so it also
 * proves NeoForge's event and Fabric's Mixin are wired.
 */
public final class InvisibilityGameTests {
    private static final String EMPTY = "empty";
    private static final BlockPos A = new BlockPos(1, 1, 1);
    /** Vanilla: an invisible mob with no armor is seen at 0.7 x 0.1 = 7% of the normal range. */
    private static final double BARE_INVISIBLE = 0.07, CLOSE = 0.001;

    private InvisibilityGameTests() {}

    private static Pig invisiblePig(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, A.above());
        pig.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200));
        pig.setInvisible(true); // the effect sets this on the mob's next tick; the test checks right away
        return pig;
    }

    @GameTest(template = EMPTY)
    public static void paintRevealsInvisibleToMobs(GameTestHelper helper) {
        Pig pig = invisiblePig(helper);
        helper.assertTrue(Math.abs(pig.getVisibilityPercent(null) - BARE_INVISIBLE) < CLOSE,
                "An unpainted invisible pig should be as hard to see as in vanilla, got " + pig.getVisibilityPercent(null));
        helper.assertTrue(SplotchManager.splotch(pig, 0xFF0000, false), "The pig should take a splotch");
        helper.assertTrue(Math.abs(pig.getVisibilityPercent(null) - 1.0) < CLOSE,
                "A painted invisible pig should be seen as if it weren't invisible, got " + pig.getVisibilityPercent(null));
        helper.assertTrue(pig.hasEffect(MobEffects.INVISIBILITY), "Paint must not remove the invisibility effect");

        SplotchManager.clear(pig);
        helper.assertTrue(Math.abs(pig.getVisibilityPercent(null) - BARE_INVISIBLE) < CLOSE,
                "Once the paint is gone the pig should be hard to see again, got " + pig.getVisibilityPercent(null));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void paintRevealsNothingWhenTurnedOff(GameTestHelper helper) {
        Pig pig = invisiblePig(helper);
        helper.assertTrue(SplotchManager.splotch(pig, 0xFF0000, false), "The pig should take a splotch");
        boolean before = PaintSettings.paintRevealsInvisibleToMobs;
        PaintSettings.paintRevealsInvisibleToMobs = false;
        try {
            helper.assertTrue(Math.abs(pig.getVisibilityPercent(null) - BARE_INVISIBLE) < CLOSE,
                    "With the option off, paint should change nothing, got " + pig.getVisibilityPercent(null));
        } finally {
            PaintSettings.paintRevealsInvisibleToMobs = before;
        }
        helper.succeed();
    }
}
