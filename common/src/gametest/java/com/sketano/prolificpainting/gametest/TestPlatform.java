package com.sketano.prolificpainting.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The few things the shared GameTests need from a loader: a machine-style fake player, and a
 * stand-in claim mod. Each loader's test entry point sets this before the tests run.
 */
public interface TestPlatform {
    /** A loader fake player, the kind Create's deployer and similar machines click with. */
    ServerPlayer fakePlayer(ServerLevel level);

    /** Makes the loader's claim hook refuse edits at {@code pos}, as a claim mod would. Returns how to undo it. */
    Runnable protectBlock(ServerLevel level, BlockPos pos);

    static TestPlatform get() {
        if (Holder.instance == null) throw new IllegalStateException("The loader's GameTest entry point didn't set TestPlatform");
        return Holder.instance;
    }

    static void set(TestPlatform platform) {
        Holder.instance = platform;
    }

    final class Holder {
        private static TestPlatform instance;

        private Holder() {}
    }
}
