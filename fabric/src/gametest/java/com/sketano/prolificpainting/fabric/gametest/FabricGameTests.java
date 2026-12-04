package com.sketano.prolificpainting.fabric.gametest;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.gametest.SharedGameTests;
import com.sketano.prolificpainting.gametest.TestPlatform;
import eu.pb4.common.protection.api.CommonProtection;
import eu.pb4.common.protection.api.ProtectionProvider;
import java.util.Collection;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Runs the shared GameTests (common/src/gametest) on Fabric. Dev only: a separate test mod, never in
 * the shipped jar. Run with: gradlew :fabric:runGametest
 */
public final class FabricGameTests implements TestPlatform {
    /** Fabric creates this class to find the generator below, so it needs a public constructor. */
    public FabricGameTests() {}

    @GameTestGenerator
    public Collection<TestFunction> tests() {
        TestPlatform.set(this);
        return SharedGameTests.all();
    }

    @Override
    public ServerPlayer fakePlayer(ServerLevel level) {
        return FakePlayer.get(level);
    }

    /** Fabric claim mods answer through the Common Protection API; this registers a stand-in claim. */
    @Override
    public Runnable protectBlock(ServerLevel level, BlockPos pos) {
        ResourceLocation id = ProlificPainting.id("test_claim");
        BlockPos claimed = pos.immutable();
        CommonProtection.register(id, new ProtectionProvider() {
            @Override
            public boolean isProtected(Level world, BlockPos at) {
                return world == level && at.equals(claimed);
            }

            @Override
            public boolean isAreaProtected(Level world, AABB area) {
                return world == level && area.contains(claimed.getCenter());
            }
        });
        return () -> CommonProtection.remove(id);
    }
}
