package com.sketano.prolificpainting.compat.distanthorizons;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.painting.ChunkPaintData;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.rendering.EDhApiBlockMaterial;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiWorldProxy;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockColorOverrideEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockStateWrapperCreatedEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiChunkProcessingEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntFunction;
import java.util.function.LongFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * Distant Horizons integration. Only loaded when DH is installed.
 *
 * <p>Follows DH's own data flow instead of adding a parallel one:
 * <ol>
 *   <li>While DH turns a chunk into LOD data ({@link DhApiChunkProcessingEvent}), a painted solid
 *       block is swapped for a {@link LodPaintBlock} state. This runs wherever DH builds LODs: the
 *       server if DH is installed there, otherwise the client. DH then saves the result and sends it
 *       to clients itself.</li>
 *   <li>Only those stand-in states have DH's color hook turned on ({@link DhApiBlockStateWrapperCreatedEvent}),
 *       so unpainted blocks cost nothing extra when DH works out colors. Glow paint gets DH's
 *       "illuminated" material, the same one DH gives light-emitting blocks.</li>
 *   <li>When paint changes, the chunk is handed back to DH's own update queue
 *       ({@code overwriteChunkDataAsync}), which dedups and debounces like a normal block edit.
 *       DH drops requests for chunks it's busy with, so those are sent again ({@link RebuildRequests}).</li>
 * </ol>
 *
 * <p>Known limit: DH only offers to swap the first block of each run of identical blocks in a
 * column, so paint under an unpainted block of the same kind (directly above it) can be missed.
 */
public final class DhCompat {
    /** Client paint lookup by chunk key, set by {@code DhClientCompat}. Null on dedicated servers. */
    public static volatile @Nullable LongFunction<? extends IntFunction<PaintEntry>> clientPaint;

    /** What to hand DH for a chunk rebuild. Builds that know DH's internals add paint to DH's change check. */
    @FunctionalInterface
    public interface ChunkArgs {
        Object[] create(LevelChunk chunk, Level level, IDhApiLevelWrapper dhLevel, RebuildRequests.Request request);
    }

    /** Default: the plain API form. DH skips chunks whose blocks didn't change, so loaders set a better one. */
    public static volatile ChunkArgs chunkArgs = (chunk, level, dhLevel, request) -> {
        request.assumeAccepted(); // no way to tell in this form
        return new Object[]{chunk, level};
    };

    /** DH keeps one wrapper per block state for good, so ours can be cached the same way. */
    private static final Map<BlockState, IDhApiBlockStateWrapper> WRAPPERS = new ConcurrentHashMap<>();
    /** Server thread only. */
    private static final RebuildRequests REQUESTS = new RebuildRequests();
    private static int serverTicks;

    private DhCompat() {}

    public static void init() {
        DhApi.events.bind(DhApiChunkProcessingEvent.class, new ChunkProcessing());
        DhApi.events.bind(DhApiBlockStateWrapperCreatedEvent.class, new WrapperCreated());
        DhApi.events.bind(DhApiBlockColorOverrideEvent.class, new ColorOverride());
        PaintManager.chunkChanged = ServerPaintIndex::markDirty;
        ProlificPainting.LOGGER.info("Distant Horizons {} found: paint will show in distant terrain.", DhApi.getModVersion());
    }

    /** Server tick: refresh the copies of changed chunks and ask DH to rebuild them, in batches. */
    public static void serverTick(MinecraftServer server) {
        if (++serverTicks < PaintSettings.dhUpdateTicks) return;
        serverTicks = 0;
        for (ServerLevel level : server.getAllLevels()) {
            Long2IntMap due = REQUESTS.due(level.dimension(), ServerPaintIndex.takeDirty(level));
            if (due.isEmpty()) continue;
            IDhApiLevelWrapper dhLevel = PaintSettings.distantHorizonsPaint ? findLevel(level) : null;
            for (Long2IntMap.Entry e : due.long2IntEntrySet()) {
                long key = e.getLongKey();
                LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
                if (chunk == null) continue; // unloaded since: DH re-reads it from disk when it needs to
                ServerPaintIndex.refresh(level, chunk);
                if (dhLevel != null) rebuild(dhLevel, chunk, level, REQUESTS.send(level.dimension(), key, e.getIntValue()));
            }
        }
    }

    /** Server stopped: forget its chunks. */
    public static void serverStopped() {
        ServerPaintIndex.clear();
        REQUESTS.clear();
    }

    /** Hands a chunk to DH's update queue (the same queue DH uses for block edits). */
    public static void rebuild(IDhApiLevelWrapper dhLevel, LevelChunk chunk, Level level, RebuildRequests.Request request) {
        try {
            DhApi.Delayed.terrainRepo.overwriteChunkDataAsync(dhLevel, chunkArgs.create(chunk, level, dhLevel, request));
        } catch (RuntimeException e) {
            ProlificPainting.LOGGER.debug("Distant Horizons didn't take a paint update for {}", chunk.getPos(), e);
        }
    }

    /** DH's wrapper for a Minecraft level, or null if DH doesn't have that level loaded (on this side). */
    @Nullable
    public static IDhApiLevelWrapper findLevel(Level level) {
        IDhApiWorldProxy world = DhApi.Delayed.worldProxy;
        if (world == null || DhApi.Delayed.terrainRepo == null) return null;
        try {
            if (!world.worldLoaded()) return null;
            for (IDhApiLevelWrapper wrapper : world.getAllLoadedLevelWrappers()) {
                if (wrapper.getWrappedMcObject() == level) return wrapper;
            }
        } catch (IllegalStateException ignored) {
            // world closing
        }
        return null;
    }

    @Nullable
    private static IntFunction<PaintEntry> chunkPaint(IDhApiLevelWrapper levelWrapper, int chunkX, int chunkZ) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (levelWrapper.getWrappedMcObject() instanceof ServerLevel level) return ServerPaintIndex.get(level.dimension(), key);
        LongFunction<? extends IntFunction<PaintEntry>> client = clientPaint;
        return client == null ? null : client.apply(key);
    }

    /** Fires on DH's worker threads, for each run of identical blocks in each column. Kept cheap. */
    private static final class ChunkProcessing extends DhApiChunkProcessingEvent {
        /**
         * The event object is reused for one whole chunk, so its paint is looked up once per chunk.
         * Weak, so a finished chunk (and its world) isn't kept alive by DH's long-lived threads.
         */
        private static final ThreadLocal<Object[]> LAST = ThreadLocal.withInitial(() -> new Object[]{new WeakReference<>(null), null});

        @Override
        public void blockOrBiomeChangedDuringChunkProcessing(DhApiEventParam<EventParam> event) {
            if (!PaintSettings.distantHorizonsPaint) return;
            EventParam p = event.value;
            Object[] last = LAST.get();
            IntFunction<PaintEntry> paint;
            if (((WeakReference<?>) last[0]).get() == p) {
                @SuppressWarnings("unchecked") IntFunction<PaintEntry> cached = (IntFunction<PaintEntry>) last[1];
                paint = cached;
            } else {
                paint = chunkPaint(p.levelWrapper, p.chunkX, p.chunkZ);
                last[0] = new WeakReference<>(p);
                last[1] = paint;
            }
            if (paint == null) return;

            PaintEntry entry = paint.apply(ChunkPaintData.pack(p.relativeBlockPosX, p.blockPosY, p.relativeBlockPosZ));
            if (entry == null) return;
            IDhApiBlockStateWrapper current = p.currentBlock;
            // Only full, solid blocks: DH draws see-through ones (glass, leaves, plants) differently,
            // and a solid stand-in would turn them into cubes.
            if (current == null || current.isAir() || current.isLiquid() || !current.isSolid() || current.getOpacity() < 16) return;
            // Paint left on a block that has since been replaced isn't shown (same rule as up close).
            if (!(current.getWrappedMcObject() instanceof BlockState state) || state.getBlock() != entry.block()) return;

            IDhApiBlockStateWrapper stand = WRAPPERS.computeIfAbsent(LodPaint.stateFor(entry),
                    s -> DhApi.Delayed.wrapperFactory.getBlockStateWrapper(new Object[]{s}, p.levelWrapper));
            p.setBlockOverride(stand);
        }
    }

    /** Once per block state: turn DH's color hook on for our stand-in states only. */
    private static final class WrapperCreated extends DhApiBlockStateWrapperCreatedEvent {
        @Override
        public void blockStateWrapperCreated(DhApiEventParam<EventParam> event) {
            if (event.value.getBlockStateWrapper().getWrappedMcObject() instanceof BlockState state
                    && state.getBlock() instanceof LodPaintBlock) {
                event.value.setAllowApiColorOverride(true);
                if (state.getValue(LodPaintBlock.GLOW)) event.value.setBlockMaterial(EDhApiBlockMaterial.ILLUMINATED);
            }
        }
    }

    /** Only fires for stand-in states (see {@link WrapperCreated}). */
    private static final class ColorOverride extends DhApiBlockColorOverrideEvent {
        @Override
        public void onBlockColorOverridden(DhApiEventParam<EventParam> event) {
            if (event.value.getBlockStateWrapper().getWrappedMcObject() instanceof BlockState state
                    && state.getBlock() instanceof LodPaintBlock) {
                int argb = LodPaint.lodColor(state);
                event.value.setColor(255, (argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF);
            }
        }
    }
}
