package com.sketano.prolificpainting.splotch.client;

import com.sketano.prolificpainting.splotch.Splotch;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;

/**
 * The client's copy of splotches, by entity id. The server only sends a list when it changes; in
 * between, the client ages splotches itself (same rules) so they fade smoothly without packets.
 * Main client thread only.
 */
public final class ClientSplotches {
    private static final Int2ObjectOpenHashMap<List<Splotch>> SPLOTCHES = new Int2ObjectOpenHashMap<>();

    private ClientSplotches() {}

    public static void set(int entityId, List<Splotch> splotches) {
        if (splotches.isEmpty()) {
            SPLOTCHES.remove(entityId);
            SplotchPlacement.forget(entityId);
            SplotchCanvas.forget(entityId);
        } else {
            SPLOTCHES.put(entityId, new ArrayList<>(splotches));
        }
    }

    public static List<Splotch> get(int entityId) {
        List<Splotch> list = SPLOTCHES.get(entityId);
        return list == null ? List.of() : list;
    }

    public static void clear() {
        SPLOTCHES.clear();
        SplotchPlacement.clear();
        SplotchCanvas.clear();
    }

    /** Every client tick: age splotches like the server does; forget entities that are gone. */
    public static void tick(int rainWash, int waterWash) {
        if (SPLOTCHES.isEmpty()) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            clear();
            return;
        }
        var it = SPLOTCHES.int2ObjectEntrySet().iterator();
        while (it.hasNext()) {
            Int2ObjectMap.Entry<List<Splotch>> entry = it.next();
            int id = entry.getIntKey(); // read before removing: the entry is invalid afterwards
            Entity entity = level.getEntity(id);
            if (entity == null || entity.isRemoved()) {
                it.remove();
                SplotchPlacement.forget(id);
                SplotchCanvas.forget(id);
                continue;
            }
            int speed = entity.isInWater() ? waterWash : entity.isInWaterOrRain() ? rainWash : 1;
            List<Splotch> list = entry.getValue();
            list.replaceAll(s -> s.aged(speed));
            list.removeIf(Splotch::expired);
            if (list.isEmpty()) {
                it.remove();
                SplotchPlacement.forget(id);
                SplotchCanvas.forget(id);
            }
        }
    }
}
