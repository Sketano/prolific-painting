package com.sketano.prolificpainting.compat.jade;

import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import net.minecraft.world.level.block.Block;

/**
 * Jade integration: "Painted: Lime (Glowing)" on painted blocks, and a painted icon. Jade finds and loads this class
 * itself, only when Jade is installed: on NeoForge through the @WailaPlugin annotation, on Fabric
 * through the "jade" entrypoint in fabric.mod.json. Client-only: the client already knows the paint of nearby
 * blocks, so there's nothing to send from the server. Jade adds an on/off toggle in its settings.
 */
@WailaPlugin
public final class PaintJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(PaintedBlockProvider.INSTANCE, Block.class);
        registration.registerBlockIcon(PaintedBlockProvider.INSTANCE, Block.class);
    }
}
