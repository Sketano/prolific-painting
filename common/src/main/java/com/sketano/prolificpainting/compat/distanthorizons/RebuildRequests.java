package com.sketano.prolificpainting.compat.distanthorizons;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntMaps;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Asks Distant Horizons again when it ignored a request to rebuild a chunk.
 *
 * <p>DH silently drops a request for a chunk it's already busy with. Since DH 3.4.1 (Dec 2026) that
 * includes the time it spends converting the chunk, when it may have read the old paint already, so
 * the newest paint would be missing in the distance until something else changed there. DH doesn't
 * report a dropped request, but it asks every chunk it accepts for its change-check hash, and our
 * chunk wrapper answers that ({@link Request#mark}). A request that was never asked was dropped.
 *
 * <p>No DH classes here. Used by one thread, except {@link Request}. Empty (and free) while no paint changes.
 */
public final class RebuildRequests {
    /**
     * DH also ignores chunks for good reasons (a dimension it's told to skip, a server that sends the
     * LODs itself), so give up after this many tries, one per update batch.
     */
    public static final int MAX_TRIES = 10;

    /** One request for one chunk. */
    public static final class Request {
        private final int tries;
        /** The same for every hash check DH makes on this request (queueing, then storing). */
        private final int stamp = ThreadLocalRandom.current().nextInt() | 1;
        /** Written by DH's threads. */
        private volatile boolean accepted;

        private Request(int tries) {
            this.tries = tries;
        }

        /** DH accepted the request and asks for the chunk's hash: makes it differ from the last one, so DH rebuilds. */
        public int mark(int hash) {
            accepted = true;
            return hash ^ stamp;
        }

        /** For requests that can't tell whether DH accepted them: don't ask again. */
        public void assumeAccepted() {
            accepted = true;
        }
    }

    /** dimension → chunk key → the latest request */
    private final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Request>> sent = new HashMap<>();

    /**
     * The chunks to ask DH for now, each with how often it was asked already: those that just changed,
     * and those DH ignored last time. Forgets the earlier requests.
     */
    public Long2IntMap due(ResourceKey<Level> dimension, LongSet changed) {
        Long2ObjectOpenHashMap<Request> earlier = sent.remove(dimension);
        if (earlier == null && changed.isEmpty()) return Long2IntMaps.EMPTY_MAP;
        Long2IntOpenHashMap due = new Long2IntOpenHashMap();
        if (earlier != null) {
            for (Long2ObjectMap.Entry<Request> e : earlier.long2ObjectEntrySet()) {
                Request request = e.getValue();
                if (!request.accepted && request.tries < MAX_TRIES) due.put(e.getLongKey(), request.tries);
            }
        }
        for (long chunk : changed) due.put(chunk, 0);
        return due;
    }

    /** Notes a new request. @param alreadyAsked from {@link #due} */
    public Request send(ResourceKey<Level> dimension, long chunk, int alreadyAsked) {
        Request request = new Request(alreadyAsked + 1);
        sent.computeIfAbsent(dimension, k -> new Long2ObjectOpenHashMap<>()).put(chunk, request);
        return request;
    }

    public void clear() {
        sent.clear();
    }
}
