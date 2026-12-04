package com.sketano.prolificpainting.registry;

import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/**
 * How a loader registers one entry. NeoForge queues it for its registry event; Fabric registers
 * it at once. Either way the returned supplier gives the registered object once registration has
 * run, so shared code never needs to know which loader it's on.
 */
public interface Registrar {
    /**
     * Registers {@code factory}'s object as {@code prolificpainting:<id>} in {@code registry}.
     * The factory may be called later than this method (NeoForge), so it must not read other
     * entries until it runs.
     */
    <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String id, Supplier<T> factory);
}
