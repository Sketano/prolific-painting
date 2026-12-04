package com.sketano.prolificpainting.fabric.client;

import com.sketano.prolificpainting.compat.distanthorizons.DhClientCompat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/** Client hooks for the Distant Horizons integration. Only loaded on clients with DH installed. */
final class DistantHorizonsFabricClient {
    private DistantHorizonsFabricClient() {}

    static void init() {
        DhClientCompat.init();
        ClientTickEvents.END_CLIENT_TICK.register(client -> DhClientCompat.tick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> DhClientCompat.clear());
    }
}
