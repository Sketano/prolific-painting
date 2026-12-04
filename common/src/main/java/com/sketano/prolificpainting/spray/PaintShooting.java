package com.sketano.prolificpainting.spray;

import com.sketano.prolificpainting.tools.PaintTools;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/** Fires one paint blob from a player, shared by the spray can and the paint gun. Server only. */
public final class PaintShooting {
    private PaintShooting() {}

    public static void fire(ServerPlayer player, PaintTools.Source source, float speed, float spread, float damage,
                            @Nullable SoundEvent sound, float volume, float pitch) {
        PaintGlobEntity glob = new PaintGlobEntity(player.level(), player, source.paint().color(), source.paint().glow(), damage);
        glob.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, speed, spread);
        player.level().addFreshEntity(glob);
        source.use(1);
        if (sound != null) player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}
