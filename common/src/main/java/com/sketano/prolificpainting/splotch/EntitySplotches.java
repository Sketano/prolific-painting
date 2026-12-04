package com.sketano.prolificpainting.splotch;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;

/** All splotches on one entity (saved with the entity, so fading continues after a restart). Server-side, main thread. */
public final class EntitySplotches {
    public static final Codec<EntitySplotches> CODEC = Splotch.CODEC.listOf().xmap(EntitySplotches::new, s -> s.splotches);

    private final List<Splotch> splotches;

    public EntitySplotches() {
        this(List.of());
    }

    private EntitySplotches(List<Splotch> splotches) {
        this.splotches = new ArrayList<>(splotches);
    }

    public List<Splotch> list() {
        return splotches;
    }

    public boolean isEmpty() {
        return splotches.isEmpty();
    }
}
