package com.sketano.prolificpainting.neoforge.compat;

import com.sketano.prolificpainting.compat.OptionalModMixinPlugin;
import net.neoforged.fml.loading.LoadingModList;

/** NeoForge's mod check for the optional Create, Flywheel and Sable Mixin configs. */
public final class NeoForgeOptionalModMixinPlugin extends OptionalModMixinPlugin {
    @Override
    protected boolean isModLoaded(String modId) {
        // ModList isn't ready this early; LoadingModList is (it's what NeoForge reads mods from).
        return LoadingModList.get().getModFileById(modId) != null;
    }
}
