package com.sketano.prolificpainting.fabric;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.registry.Registrar;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;

/**
 * Fabric side of {@link Registrar}. Fabric has no deferred registration: entries go straight into
 * the vanilla registry while the mod initializes, so the returned supplier just hands back the object.
 */
final class FabricRegistrar implements Registrar {
    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String id, Supplier<T> factory) {
        Registry<R> target = (Registry<R>) BuiltInRegistries.REGISTRY.get(registry.location());
        if (target == null) throw new IllegalArgumentException("Unknown registry " + registry.location() + " for " + id);
        T value = Registry.register(target, ProlificPainting.id(id), factory.get());
        return () -> value;
    }
}
