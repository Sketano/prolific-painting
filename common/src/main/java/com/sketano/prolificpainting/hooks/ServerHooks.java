package com.sketano.prolificpainting.hooks;

import com.sketano.prolificpainting.painted.PaintedBlocks;
import com.sketano.prolificpainting.painting.PaintCarry;
import com.sketano.prolificpainting.painting.PistonPaint;
import com.sketano.prolificpainting.splotch.SplotchManager;
import com.sketano.prolificpainting.tools.held.HeldTools;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * What the mod does on general game events (ticks, entities loading, players leaving). Each loader
 * calls these from its own events, so both loaders do exactly the same thing and adding a new
 * feature's hook means touching one shared place. Server-side logic only: nothing here may load a
 * client class. The client's side is ClientHooks.
 */
public final class ServerHooks {
    private ServerHooks() {}

    /** End of every server tick. Each feature returns at once when it has nothing to do. */
    public static void onServerTick(MinecraftServer server) {
        HeldTools.tick(server);
        SplotchManager.tick();
        PaintedBlocks.tick();
        PaintCarry.tick();
        PistonPaint.tick();
    }

    /** Forget per-world state so it can't leak into the next world opened in the same game. */
    public static void onServerStopped() {
        PaintCarry.clear();
        PistonPaint.clear();
    }

    /** {@code player} starts receiving updates about {@code target}: send it the target's paint. */
    public static void onStartTracking(ServerPlayer player, Entity target) {
        if (target instanceof LivingEntity living) SplotchManager.onStartTracking(player, living);
        PaintCarry.onStartTracking(player, target);
    }

    /** An entity was added to a level (spawned, or loaded with its chunk when {@code loadedFromDisk}). */
    public static void onEntityJoin(Level level, Entity entity, boolean loadedFromDisk) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (entity instanceof LivingEntity living) SplotchManager.onEntityLoaded(living);
        PaintCarry.onEntityJoin(serverLevel, entity, loadedFromDisk);
    }

    /** An entity was removed from a server level (died, unloaded, or a falling block landed). */
    public static void onEntityLeave(ServerLevel level, Entity entity) {
        PaintCarry.onEntityLeave(level, entity);
    }

    public static void onPlayerLoggedOut(ServerPlayer player) {
        HeldTools.stop(player);
    }
}
