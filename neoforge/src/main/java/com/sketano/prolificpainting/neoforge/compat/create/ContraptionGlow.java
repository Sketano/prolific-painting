package com.sketano.prolificpainting.neoforge.compat.create;

/**
 * Glow paint on Create contraptions drawn without Flywheel (Dec 4, Sketano: glow paint on
 * contraptions didn't glow, with Flywheel on or off).
 *
 * <p>Create builds a contraption into one buffer, then draws it with the world's light at each
 * block, throwing away the light stored in the vertices. Glowing quads carry full brightness in
 * their own data, so that was lost. Create's buffers have a "hybrid" mode that keeps the brighter of
 * the stored and world light; it's just never used for contraptions, because the stored light was
 * the contraption's own light (from its private render world), which would light it wrongly.
 *
 * <p>So, only while Create builds a contraption buffer: each vertex stores only the quad's baked
 * light (0 for normal blocks, full brightness for glow paint), and the finished buffer is marked.
 * Marked buffers are drawn in hybrid mode: normal blocks get exactly the world light as before,
 * glowing ones full brightness. Client render thread only.
 */
public final class ContraptionGlow {
    private ContraptionGlow() {}

    /** The thread building a contraption buffer right now, or null. */
    private static volatile Thread building;

    /** A Create buffer that should keep its stored (baked) light. Added to Create's buffer class by Mixin. */
    public interface KeepsBakedLight {
        void prolificpainting$keepBakedLight();
    }

    public static void startBuild() {
        building = Thread.currentThread();
    }

    /** Build finished: mark the buffer (if it's the kind we know) and stop. */
    public static void endBuild(Object buffer) {
        building = null;
        if (buffer instanceof KeepsBakedLight keep) keep.prolificpainting$keepBakedLight();
    }

    /** True while this thread is building a contraption buffer. */
    public static boolean building() {
        return building == Thread.currentThread();
    }
}
