package com.sketano.prolificpainting.spray.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.HeldToolClient;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * The spray can's hiss: one looping sound per spraying player, following them, starting at once
 * when spraying starts and fading out when it stops (or the can runs dry). Client only; driven by the held-tool
 * state the server already syncs, so it costs no extra packets.
 */
public final class SprayLoopSound extends AbstractTickableSoundInstance {
    /** Starts at full volume (a spray starts sharply; a fade-in read as lag). Fades out over this many ticks. */
    private static final float FADE_OUT_TICKS = 6;

    private static final Int2ObjectMap<SprayLoopSound> PLAYING = new Int2ObjectOpenHashMap<>();

    private final Player player;
    private float fade;

    private SprayLoopSound(Player player) {
        super(ModContent.sprayLoopSound.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        this.looping = true;
        this.delay = 0;
        this.fade = 1.0f;
        this.volume = (float) PaintSettings.spraySoundVolume;
        this.x = player.getX();
        this.y = player.getY();
        this.z = player.getZ();
    }

    /** Client tick: starts a sound for anyone who began spraying. */
    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            PLAYING.clear();
            return;
        }
        PLAYING.values().removeIf(SprayLoopSound::isStopped);
        for (Player player : level.players()) {
            if (isSpraying(player) && !PLAYING.containsKey(player.getId())) {
                SprayLoopSound sound = new SprayLoopSound(player);
                PLAYING.put(player.getId(), sound);
                mc.getSoundManager().play(sound);
            }
        }
    }

    private static boolean isSpraying(Player player) {
        return HeldToolClient.isHolding(player)
                && (player.getMainHandItem().is(ModContent.sprayCan.get()) || player.getOffhandItem().is(ModContent.sprayCan.get()));
    }

    @Override
    public void tick() {
        if (player.isRemoved()) {
            stop();
            return;
        }
        // Pressing again while it's fading out brings it straight back up (no overlap).
        fade = isSpraying(player) ? 1.0f : fade - 1.0f / FADE_OUT_TICKS;
        if (fade <= 0.0f) {
            stop();
            return;
        }
        volume = fade * (float) PaintSettings.spraySoundVolume;
        x = player.getX();
        y = player.getY();
        z = player.getZ();
    }

    @Override
    public boolean canStartSilent() {
        return true; // the spray volume option may be 0
    }
}
