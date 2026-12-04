package com.sketano.prolificpainting.client.texture;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Finds the paintable copy of a block sprite. Called from chunk meshing threads, so the cache is
 * concurrent. Cleared whenever the block atlas is rebuilt.
 */
public final class PaintableSprites {
    private static final Map<TextureAtlasSprite, TextureAtlasSprite> CACHE = new ConcurrentHashMap<>();

    private PaintableSprites() {}

    /** The paintable copy, or the original sprite if there isn't one (it then gets plain tinting). */
    public static TextureAtlasSprite paintable(TextureAtlasSprite original) {
        return CACHE.computeIfAbsent(original, PaintableSprites::lookUp);
    }

    public static void clearCache() {
        CACHE.clear();
    }

    private static TextureAtlasSprite lookUp(TextureAtlasSprite original) {
        TextureAtlas atlas = Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite copy = atlas.getSprite(PaintableTextureSource.paintableId(original.contents().name()));
        return copy.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? original : copy;
    }
}
