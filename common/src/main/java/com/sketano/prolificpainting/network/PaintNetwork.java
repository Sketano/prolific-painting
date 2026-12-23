package com.sketano.prolificpainting.network;

/** Version of our packets. Bump it whenever what a packet contains changes. */
public final class PaintNetwork {
    /**
     * NeoForge compares this when a player joins and refuses a mismatch with a message. Fabric has no
     * such check, so the packets that changed (chunk paint, paint changes, falling blocks) also carry
     * it in their ID: the server then sees that an older client can't read them and doesn't send them
     * (paint won't show), instead of breaking the connection.
     *
     * <p>1: one packet per painted block. 2: compact, grouped paint packets, with paint per face.
     */
    public static final String VERSION = "2";

    private PaintNetwork() {}
}
