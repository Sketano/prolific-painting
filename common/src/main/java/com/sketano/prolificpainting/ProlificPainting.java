package com.sketano.prolificpainting;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/** Shared constants. Loader entry points live in the neoforge/ and fabric/ modules. */
public final class ProlificPainting {
    public static final String MOD_ID = "prolificpainting";
    public static final Logger LOGGER = LogUtils.getLogger();

    private ProlificPainting() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
