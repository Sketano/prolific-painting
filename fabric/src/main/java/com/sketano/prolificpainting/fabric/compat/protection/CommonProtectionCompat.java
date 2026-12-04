package com.sketano.prolificpainting.fabric.compat.protection;

import eu.pb4.common.protection.api.CommonProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Asks Fabric claim mods (through Patbox's Common Protection API, which most of them implement and
 * bundle) whether a player may change a block. Only loaded when that API is installed: nothing
 * outside this package names its classes.
 */
public final class CommonProtectionCompat {
    /** The API's mod id, for FabricLoader.isModLoaded. */
    public static final String MOD_ID = "common-protection-api";

    private CommonProtectionCompat() {}

    /**
     * "Place" rather than "break": painting changes how a block looks without removing it, the same
     * question NeoForge answers with its block-place event (see NeoForgePlatformHelper).
     */
    public static boolean canEdit(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return CommonProtection.canPlaceBlock(level, pos, player.getGameProfile(), player);
    }
}
