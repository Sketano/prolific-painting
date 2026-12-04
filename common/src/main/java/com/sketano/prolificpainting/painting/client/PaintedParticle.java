package com.sketano.prolificpainting.painting.client;

/**
 * Added to vanilla's block particle by mixin/TerrainParticleMixin. NeoForge picks the particle's
 * texture again after making it (TerrainParticle.updateSprite), so its own Mixin calls this to put
 * the paintable texture back.
 */
public interface PaintedParticle {
    /** Switches a painted particle back to the paintable texture. Does nothing for unpainted ones. */
    void prolificpainting$repaint();
}
