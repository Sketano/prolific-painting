package com.sketano.prolificpainting.client;

import java.util.function.Function;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;

/**
 * How the loader finds an extra (standalone) model we asked it to load, such as the roller's parts.
 * NeoForge and Fabric name these models differently; each loader sets this in its client setup.
 */
public final class ToolModels {
    private ToolModels() {}

    /** Model by its file ID (e.g. prolificpainting:item/paint_roller_handle). Set by the loader. */
    public static volatile Function<ResourceLocation, BakedModel> lookup = id -> {
        throw new IllegalStateException("The loader didn't set ToolModels.lookup");
    };
}
