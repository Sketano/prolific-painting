package com.sketano.prolificpainting.painting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.network.FallingPaintPayload;
import com.sketano.prolificpainting.platform.Services;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Paint that leaves its block and comes back as other blocks (Nov 30, Sketano):
 * <ul>
 * <li><b>Falling blocks</b> (sand, gravel, anvils...): the block turns into an entity, so its spot
 * becomes air and the keep-paint rule drops the paint. The paint removed there this tick is handed
 * to the falling entity, travels with it (saved with it), and goes back on the block it places when
 * it lands. If it breaks into an item instead, the paint is gone.</li>
 * <li><b>Painted saplings</b> (and fungi, mushrooms, azaleas: anything firing the loader's
 * "feature grows" event): every block the growth places at or above the sapling, near it, during
 * that tick gets the sapling's paint at the end of the tick. Ground changes below (podzol, dirt)
 * stay plain.</li>
 * </ul>
 * Server thread only. Costs nothing while no painted falling block or growing sapling exists: the
 * block-change hook only reports here while {@link #watching()} is true.
 */
public final class PaintCarry {
    private PaintCarry() {}

    /** Paint carried by an entity. */
    public record CarriedPaint(int color, boolean glow) {
        public static final Codec<CarriedPaint> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("color").forGetter(CarriedPaint::color),
                Codec.BOOL.optionalFieldOf("glow", false).forGetter(CarriedPaint::glow)
        ).apply(i, CarriedPaint::new));
    }

    /** How far from the sapling a growth's blocks may be and still get its paint (a big jungle tree fits). */
    private static final int GROWTH_RADIUS = 16, GROWTH_HEIGHT = 48;

    /** Painted blocks that became air or liquid this tick, by spot. Usually empty. */
    private static final Map<ServerLevel, Long2ObjectMap<PaintEntry>> REMOVED = new IdentityHashMap<>();
    /** The first block placed at each spot this tick, recorded only while painted falling blocks exist. */
    private static final Map<ServerLevel, Long2ObjectMap<Block>> PLACED = new IdentityHashMap<>();
    /** Falling blocks carrying paint. Weak: an entity that vanishes without a leave event isn't kept. */
    private static final Set<FallingBlockEntity> FALLING = Collections.newSetFromMap(new WeakHashMap<>());
    private static final List<Growth> GROWTHS = new ArrayList<>();

    private record Growth(ServerLevel level, BlockPos origin, PaintEntry paint, LongSet placed) {
        boolean covers(ServerLevel at, BlockPos pos) {
            if (at != level) return false;
            int dy = pos.getY() - origin.getY();
            return dy >= 0 && dy <= GROWTH_HEIGHT
                    && Math.abs(pos.getX() - origin.getX()) <= GROWTH_RADIUS && Math.abs(pos.getZ() - origin.getZ()) <= GROWTH_RADIUS;
        }
    }

    /** True while block changes need reporting to {@link #onBlockChanged}. */
    public static boolean watching() {
        return !FALLING.isEmpty() || !GROWTHS.isEmpty();
    }

    /** From PaintManager: paint was dropped because its block became air or liquid. */
    static void onPaintRemoved(ServerLevel level, BlockPos pos, BlockState newState, PaintEntry entry) {
        if (!PaintSettings.fallingBlockPaint) return;
        if (newState.isAir() || newState.getBlock() instanceof LiquidBlock) {
            REMOVED.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>()).put(pos.asLong(), entry);
        }
    }

    /** From the chunk-level block hook, only while {@link #watching()}. */
    public static void onBlockChanged(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir()) return;
        if (!FALLING.isEmpty()) {
            PLACED.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>()).putIfAbsent(pos.asLong(), state.getBlock());
        }
        for (Growth growth : GROWTHS) {
            if (growth.covers(level, pos)) growth.placed().add(pos.asLong());
        }
    }

    // --- Falling blocks ---

    /** An entity joined a server level. */
    public static void onEntityJoin(ServerLevel level, Entity entity, boolean loadedFromDisk) {
        if (!(entity instanceof FallingBlockEntity falling)) return;
        // Already carrying paint: loaded from disk with it. Checked first because Fabric can't tell
        // a loaded entity from a new one and always passes false.
        if (Services.PLATFORM.getCarriedPaint(falling) != null) {
            FALLING.add(falling);
            return;
        }
        if (loadedFromDisk) return;
        Long2ObjectMap<PaintEntry> removed = REMOVED.get(level);
        PaintEntry paint = removed == null ? null : removed.get(falling.blockPosition().asLong());
        // Vanilla makes the entity at the block's own spot, right after removing the block.
        if (paint == null || paint.block() != falling.getBlockState().getBlock()) return;
        CarriedPaint carried = new CarriedPaint(paint.color(), paint.glow());
        Services.PLATFORM.setCarriedPaint(falling, carried);
        FALLING.add(falling);
        // Fabric adds a new entity to players' view before reporting it, so onStartTracking already
        // ran without paint and the block fell unpainted until it landed (Sketano, Dec 4). Tell
        // players watching the chunk now. On NeoForge this arrives just before the entity itself and
        // is sent again when tracking starts: one tiny packet extra per painted falling block, and the
        // client keeps paint by entity id, so the order doesn't matter.
        Services.PLATFORM.sendToPlayersTrackingEntityAndSelf(falling, new FallingPaintPayload(falling.getId(), carried.color(), carried.glow()));
    }

    /** An entity left a server level: a falling block that just landed puts its paint back. */
    public static void onEntityLeave(ServerLevel level, Entity entity) {
        if (!(entity instanceof FallingBlockEntity falling) || !FALLING.remove(falling)) return;
        if (falling.getRemovalReason() != Entity.RemovalReason.DISCARDED) return; // unloaded: saved with the entity
        CarriedPaint paint = Services.PLATFORM.getCarriedPaint(falling);
        if (paint == null) return;
        BlockPos pos = falling.blockPosition();
        Long2ObjectMap<Block> placed = PLACED.get(level);
        // Only if it really placed its block here this tick (not when it broke into an item).
        if (placed != null && placed.get(pos.asLong()) == falling.getBlockState().getBlock()) {
            PaintManager.paint(level, pos, paint.color(), paint.glow());
        }
    }

    /** A player starts seeing an entity: send the paint of a painted falling block. */
    public static void onStartTracking(ServerPlayer player, Entity entity) {
        if (!(entity instanceof FallingBlockEntity falling)) return;
        CarriedPaint paint = Services.PLATFORM.getCarriedPaint(falling);
        if (paint != null) Services.PLATFORM.sendToPlayer(player, new FallingPaintPayload(falling.getId(), paint.color(), paint.glow()));
    }

    // --- Growing saplings ---

    /** The loader's "a sapling/fungus/mushroom is about to grow" event, before anything changes. */
    public static void onGrowFeature(LevelAccessor accessor, BlockPos pos) {
        if (!PaintSettings.paintedSaplingTrees || !(accessor instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        PaintEntry paint = PaintManager.get(level, pos);
        if (paint != null) GROWTHS.add(new Growth(level, pos.immutable(), paint, new LongOpenHashSet()));
    }

    /** End of every server tick. */
    public static void tick() {
        if (!GROWTHS.isEmpty()) {
            List<Growth> done = new ArrayList<>(GROWTHS);
            GROWTHS.clear();
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (Growth growth : done) {
                for (long packed : growth.placed()) {
                    at.set(packed);
                    BlockState state = growth.level().getBlockState(at);
                    if (!state.isAir() && !(state.getBlock() instanceof LiquidBlock)) {
                        PaintManager.paint(growth.level(), at.immutable(), growth.paint().color(), growth.paint().glow());
                    }
                }
            }
        }
        REMOVED.clear();
        PLACED.clear();
    }

    /** Server stopped: forget levels. */
    public static void clear() {
        REMOVED.clear();
        PLACED.clear();
        FALLING.clear();
        GROWTHS.clear();
    }

}
