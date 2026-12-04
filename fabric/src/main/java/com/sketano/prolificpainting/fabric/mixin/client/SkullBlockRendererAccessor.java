package com.sketano.prolificpainting.fabric.mixin.client;

import java.util.Map;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads vanilla's private head-type → skin table, which painted heads need to find a head's texture.
 * No event or API exposes it on Fabric (NeoForge makes the field public instead). Read-only accessor:
 * it changes no code.
 */
@Mixin(SkullBlockRenderer.class)
public interface SkullBlockRendererAccessor {
    @Accessor("SKIN_BY_TYPE")
    static Map<SkullBlock.Type, ResourceLocation> prolificpainting$skinByType() {
        throw new AssertionError("Mixin accessor not applied");
    }
}
