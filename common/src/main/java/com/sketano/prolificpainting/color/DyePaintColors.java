package com.sketano.prolificpainting.color;

import com.sketano.prolificpainting.ProlificPainting;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Turns dye items into paint colors using vanilla's own dye system.
 *
 * Dye mods that add their colors to vanilla's DyeColor list (Dye Depot does) work automatically:
 * we never hardcode or copy another mod's colors, we just ask the game.
 */
public final class DyePaintColors {
    /** Convention tags (c:dyes/red, ...) so dyes that aren't DyeItems still count. Built lazily, once. */
    private static volatile Map<DyeColor, TagKey<Item>> dyeTags;

    private DyePaintColors() {}

    /** The paint color (0xRRGGBB) for this item, or empty if it isn't a dye. */
    public static OptionalInt colorOf(ItemStack stack) {
        DyeColor dye = dyeOf(stack);
        return dye == null ? OptionalInt.empty() : OptionalInt.of(dye.getTextureDiffuseColor() & 0xFFFFFF);
    }

    public static DyeColor dyeOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.getItem() instanceof DyeItem dyeItem) return dyeItem.getDyeColor();
        for (Map.Entry<DyeColor, TagKey<Item>> entry : tags().entrySet()) {
            if (stack.is(entry.getValue())) return entry.getKey();
        }
        return null;
    }

    private static Map<DyeColor, TagKey<Item>> tags() {
        Map<DyeColor, TagKey<Item>> map = dyeTags;
        if (map == null) {
            map = new EnumMap<>(DyeColor.class);
            for (DyeColor color : DyeColor.values()) {
                map.put(color, TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dyes/" + color.getName())));
            }
            dyeTags = map;
            ProlificPainting.LOGGER.info("Prolific Painting found {} dye colors", map.size());
        }
        return map;
    }
}
