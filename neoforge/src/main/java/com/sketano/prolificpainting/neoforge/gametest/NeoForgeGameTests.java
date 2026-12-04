package com.sketano.prolificpainting.neoforge.gametest;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.gametest.SharedGameTests;
import com.sketano.prolificpainting.gametest.TestPlatform;
import java.util.Collection;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Runs the shared GameTests (common/src/gametest) on NeoForge. Dev only: excluded from the jar.
 * Run with: gradlew :neoforge:runGameTestServer
 */
@GameTestHolder(ProlificPainting.MOD_ID)
public final class NeoForgeGameTests implements TestPlatform {
    private NeoForgeGameTests() {}

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        TestPlatform.set(new NeoForgeGameTests());
        return SharedGameTests.all();
    }

    @Override
    public ServerPlayer fakePlayer(ServerLevel level) {
        return FakePlayerFactory.getMinecraft(level);
    }

    /** Claim mods on NeoForge cancel the block-place event; our claim check fires one (see NeoForgePlatformHelper). */
    @Override
    public Runnable protectBlock(ServerLevel level, BlockPos pos) {
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(pos)) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(claim);
        return () -> NeoForge.EVENT_BUS.unregister(claim);
    }
}
