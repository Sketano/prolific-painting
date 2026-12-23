package com.sketano.prolificpainting.client.blockentity;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.ClientPaintCache;
import com.sketano.prolificpainting.client.texture.PaintableTextureSource;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintFamilies;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Paints block entities (chests, signs, beds, shulker boxes, decorated pots, the bell body; mob and
 * player heads through {@link SkullPainting}).
 *
 * These are drawn by their own renderers, not by block models, so the model-swapping trick doesn't
 * reach them. Instead, while a painted block entity is drawn, its buffers are wrapped: every vertex
 * gets the paint color, and its texture coordinates are moved from the original sprite to that
 * sprite's paintable (grayscale) copy in the same atlas. Same "Color blend" look as painted blocks.
 *
 * Hooked from one small mixin per loader (the buffers passed to BlockEntityRenderDispatcher.render).
 * Banners are left out for now (their patterns are already dye-colored). Unknown render types and
 * modded block-entity textures pass through unpainted. Client option paintBlockEntities turns it off.
 *
 * Renderers that draw block models themselves with the block render types (solid, cutout...), like
 * Create's sliding doors while they open, are painted too (Nov 30): every block texture already has a
 * paintable copy. Only those render types, so items a block entity shows (on a depot, a campfire)
 * keep their own look: items are drawn with the entity render types.
 */
public final class BlockEntityPainting {
    /** Atlases that hold block-entity textures, and which texture folder in each has paintable copies. */
    private static final Map<ResourceLocation, String> ATLASES = Map.of(
            Sheets.CHEST_SHEET, "entity/chest",
            Sheets.SIGN_SHEET, "entity/signs",
            Sheets.BED_SHEET, "entity/bed",
            Sheets.SHULKER_SHEET, "entity/shulker",
            Sheets.DECORATED_POT_SHEET, "entity/decorated_pot",
            InventoryMenu.BLOCK_ATLAS, "entity/bell");
    /** The render types block-entity renderers build from an atlas. */
    private static final List<Function<ResourceLocation, RenderType>> FACTORIES = List.of(
            RenderType::entitySolid, RenderType::entityCutout, RenderType::entityCutoutNoCull, RenderType::entityTranslucent);

    /** Render types used to draw block models (the same ones chunks use). */
    private static final List<RenderType> BLOCK_TYPES = List.of(
            RenderType.solid(), RenderType.cutout(), RenderType.cutoutMipped(), RenderType.translucent());

    /** Original→paintable sprite pairs for each render type we know how to paint. Render thread only. */
    private static final Map<RenderType, SpriteIndex> PAIRS = new IdentityHashMap<>();

    /**
     * The block atlas index on its own, for chunk-meshing threads (painted connected-texture
     * blocks look up their real sprite there). Replaced whole on atlas reload, never changed after.
     */
    private static volatile SpriteIndex blockIndex;

    public record SpritePair(TextureAtlasSprite original, TextureAtlasSprite paintable) {}

    private BlockEntityPainting() {}

    /** Called after an atlas is (re)built: pair up its sprites with their paintable copies. */
    public static void onAtlasStitched(TextureAtlas atlas) {
        if (atlas.location().equals(InventoryMenu.BLOCK_ATLAS)) {
            SpriteIndex blocks = new SpriteIndex(pairs(atlas, "block"));
            for (RenderType type : BLOCK_TYPES) PAIRS.put(type, blocks);
            blockIndex = blocks;
        }
        String directory = ATLASES.get(atlas.location());
        if (directory == null) return;
        SpriteIndex index = new SpriteIndex(pairs(atlas, directory));
        for (Function<ResourceLocation, RenderType> factory : FACTORIES) PAIRS.put(factory.apply(atlas.location()), index);
    }

    private static List<SpritePair> pairs(TextureAtlas atlas, String directory) {
        Set<ResourceLocation> copied = PaintableTextureSource.COPIED.getOrDefault(directory, Set.of());
        List<SpritePair> pairs = new ArrayList<>();
        for (ResourceLocation id : copied) {
            TextureAtlasSprite original = atlas.getSprite(id);
            TextureAtlasSprite paintable = atlas.getSprite(PaintableTextureSource.paintableId(id));
            if (!isMissing(original) && !isMissing(paintable)) pairs.add(new SpritePair(original, paintable));
        }
        return pairs;
    }

    /** Wraps the buffers for one block entity if it's painted; otherwise returns them unchanged. */
    public static MultiBufferSource wrap(BlockEntity blockEntity, MultiBufferSource buffers) {
        if (!PaintSettings.paintBlockEntities || PAIRS.isEmpty()) return buffers;
        PaintEntry paint = blockEntity.getLevel() == null ? null
                : com.sketano.prolificpainting.client.PaintLookup.get(blockEntity.getLevel(), blockEntity.getBlockPos());
        if (paint == null || !PaintFamilies.keepsPaint(paint.block(), blockEntity.getBlockState())) return buffers;
        // Parts drawn by special code don't say which face they belong to: with paint on separate
        // faces they stay unpainted, rather than all taking one face's color.
        if (paint.faces() != null) return buffers;
        // Heads draw from a mob skin, not an atlas sprite: see SkullPainting.
        if (blockEntity instanceof net.minecraft.world.level.block.entity.SkullBlockEntity head) return SkullPainting.wrap(head, paint, buffers);
        return type -> {
            com.mojang.blaze3d.vertex.VertexConsumer original = buffers.getBuffer(type);
            SpriteIndex pairs = PAIRS.get(type);
            // Only quads: vertices are grouped in fours to find their sprite (see PaintingVertexConsumer).
            if (type.mode() != com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS) return original;
            return pairs == null || pairs.isEmpty() ? original : new PaintingVertexConsumer(original, pairs, paint.color(), paint.glow());
        };
    }

    /**
     * The block-atlas sprite pair under a texture coordinate, or null (used by the Flywheel paint
     * and by painted connected-texture blocks). Safe from any thread.
     */
    @org.jetbrains.annotations.Nullable
    public static SpritePair blockSprite(float u, float v) {
        SpriteIndex index = blockIndex;
        return index == null ? null : index.find(u, v);
    }

    private static boolean isMissing(TextureAtlasSprite sprite) {
        return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation());
    }

}
