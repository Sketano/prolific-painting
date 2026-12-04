package com.sketano.prolificpainting.neoforge.gametest;

import com.sketano.prolificpainting.ProlificPainting;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Registry IDs are saved in worlds and used by datapacks, so they must never change by accident.
 * Registration moved into shared code for the Fabric port (registry/ModRegistration); this pins
 * every ID it registers, written out by hand on purpose. The Fabric module will run the same check.
 */
@GameTestHolder(ProlificPainting.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegistryGameTests {
    private RegistryGameTests() {}

    private static final Map<Registry<?>, List<String>> EXPECTED = Map.of(
            BuiltInRegistries.BLOCK, List.of("paint_cauldron", "paint_bucket", "lod_paint"),
            BuiltInRegistries.ITEM, List.of("paint_bucket", "paint_roller", "spray_can", "icon", "palette", "paint_gun", "scrubbing_sponge"),
            BuiltInRegistries.ENTITY_TYPE, List.of("paint_glob"),
            BuiltInRegistries.DATA_COMPONENT_TYPE, List.of("paint", "palette", "bucket_open", "painted"),
            BuiltInRegistries.SOUND_EVENT, List.of("item.spray_can.spray"),
            BuiltInRegistries.TRIGGER_TYPES, List.of("painted", "made_glow_paint"),
            BuiltInRegistries.CREATIVE_MODE_TAB, List.of("main"));

    @GameTest(template = "empty")
    public static void registryIdsUnchanged(GameTestHelper helper) {
        for (Map.Entry<Registry<?>, List<String>> entry : EXPECTED.entrySet()) {
            Registry<?> registry = entry.getKey();
            for (String id : entry.getValue()) {
                ResourceLocation location = ProlificPainting.id(id);
                helper.assertTrue(registry.containsKey(location), "Missing " + location + " in " + registry.key().location());
            }
            long ours = registry.keySet().stream().filter(key -> key.getNamespace().equals(ProlificPainting.MOD_ID)).count();
            helper.assertTrue(ours == entry.getValue().size(),
                    "Unexpected entries in " + registry.key().location() + ": expected " + entry.getValue().size() + ", found " + ours);
        }
        helper.succeed();
    }
}
