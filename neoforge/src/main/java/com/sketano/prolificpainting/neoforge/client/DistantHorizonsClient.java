package com.sketano.prolificpainting.neoforge.client;

import com.sketano.prolificpainting.compat.distanthorizons.DhClientCompat;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client hooks for the Distant Horizons integration. Only loaded on clients with DH installed. */
final class DistantHorizonsClient {
    private DistantHorizonsClient() {}

    static void init() {
        DhClientCompat.init();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> DhClientCompat.tick());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> DhClientCompat.clear());
    }
}
