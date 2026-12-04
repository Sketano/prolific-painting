package com.sketano.prolificpainting.neoforge;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.registry.Registrar;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** NeoForge side of {@link Registrar}: one DeferredRegister per registry, all hooked up in {@link #registerAll}. */
final class NeoForgeRegistrar implements Registrar {
    private final Map<ResourceKey<?>, DeferredRegister<?>> registers = new LinkedHashMap<>();

    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String id, Supplier<T> factory) {
        DeferredRegister<R> register = (DeferredRegister<R>) registers.computeIfAbsent(registry,
                key -> DeferredRegister.create(registry, ProlificPainting.MOD_ID));
        return register.register(id, factory);
    }

    /** Call after everything is registered with this registrar. */
    void registerAll(IEventBus modBus) {
        registers.values().forEach(register -> register.register(modBus));
    }
}
